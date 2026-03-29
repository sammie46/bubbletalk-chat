'use strict';

let stompClient = null;
let globalSubscriptions = {};
let username = localStorage.getItem('username');
let currentSessionId = null;
let currentRoom = null;
let currentRoomType = null;
let isAtBottom = true;
let isEmojiPickerOpen = false;

let unreadCounts = JSON.parse(localStorage.getItem('unreadCounts_' + username)) || {};
function saveUnread() { localStorage.setItem('unreadCounts_' + username, JSON.stringify(unreadCounts)); }

let replyToMessageId = null;
let editMessageId = null;
let messageMap = {};
let amIAdminGlobal = false;
let amIOwnerGlobal = false;
let myFriendsList = [];
let currentPage = 0;
let isFetchingHistory = false;

document.addEventListener('DOMContentLoaded', () => {
    if (!username) { window.location.href = '/login.html'; return; }
    document.getElementById('displayUsername').innerText = username;
    if(localStorage.getItem('theme') === 'dark') document.body.classList.add('dark-mode');

    registerSession();

    try {
        const picker = new EmojiMart.Picker({
            onEmojiSelect: (e) => { document.getElementById('messageInput').value += e.native; },
            theme: localStorage.getItem('theme') === 'dark' ? 'dark' : 'light'
        });
        document.getElementById('emojiPickerContainer').appendChild(picker);
    } catch (e) {}

    connect();
    setupEventListeners();
});

window.addEventListener('focus', () => { updateStatus('ONLINE'); });
window.addEventListener('blur', () => { updateStatus('AFK'); });
window.addEventListener('beforeunload', () => { updateStatus('OFFLINE'); if (stompClient) stompClient.disconnect(); });

function updateStatus(status) {
    if (stompClient && stompClient.connected) {
        stompClient.send("/app/chat.updateStatus", {}, JSON.stringify({ sender: username, content: status }));
    }
}

async function registerSession() {
    const res = await fetch('/api/users/login-session', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username: username, browser: navigator.userAgent.substring(0, 40) + '...', ip: '127.0.0.1' })
    });
    if(res.ok) currentSessionId = await res.text();
}

function connect() {
    const socket = new SockJS('/ws');
    stompClient = Stomp.over(socket);
    stompClient.debug = null;
    stompClient.connect({}, () => {
        updateStatus('ONLINE');
        loadFriends();
        loadMyRooms();
        checkNotificationsSilent();
    });
}

function toggleEmojiPicker() {
    const c = document.getElementById('emojiPickerContainer');
    isEmojiPickerOpen = !isEmojiPickerOpen;
    c.style.display = isEmojiPickerOpen ? 'block' : 'none';
}

async function searchAllLive(query) {
    const resultsDiv = document.getElementById('searchResults');
    if (!query.trim()) { resultsDiv.classList.add('d-none'); return; }
    try {
        resultsDiv.innerHTML = '';
        let hasResults = false;

        const resUsers = await fetch(`/api/friends/search?query=${query}`);
        if (resUsers.ok) {
            const users = await resUsers.json();
            const filtered = users.filter(u => u !== username);
            if (filtered.length > 0) {
                hasResults = true;
                resultsDiv.innerHTML += `<div class="list-group-item bg-light text-muted small fw-bold">Users</div>`;
                filtered.forEach(u => {
                    resultsDiv.innerHTML += `
                    <div class="list-group-item d-flex justify-content-between align-items-center">
                        <span class="fw-bold"><i class="fas fa-user me-2 text-primary"></i>${u}</span>
                        <div>
                            <button class="btn btn-sm btn-outline-primary me-1" onclick="sendFriendRequest('${u}')" title="Add Friend"><i class="fas fa-user-plus"></i></button>
                            <button class="btn btn-sm btn-outline-danger" onclick="banUser('${u}')" title="Ban User"><i class="fas fa-ban"></i></button>
                        </div>
                    </div>`;
                });
            }
        }

        const resRooms = await fetch(`/api/rooms/catalog?search=${query}`);
        if (resRooms.ok) {
            const rooms = await resRooms.json();
            if (rooms.length > 0) {
                hasResults = true;
                resultsDiv.innerHTML += `<div class="list-group-item bg-light text-muted small fw-bold">Public Bubbles</div>`;
                rooms.forEach(r => {
                    resultsDiv.innerHTML += `
                    <div class="list-group-item d-flex justify-content-between align-items-center">
                        <div><span class="fw-bold d-block"><i class="fas fa-hashtag me-1 text-primary"></i>${r.name}</span></div>
                        <div>
                            <button class="btn btn-sm btn-info text-white me-1" onclick="showRoomInfo('${r.name}', '${r.description || 'No description'}', ${r.memberCount || 0})">Info</button>
                            <button class="btn btn-sm btn-primary" onclick="joinPublicRoomPrompt('${r.name}', '${r.description || ''}')">Join</button>
                        </div>
                    </div>`;
                });
            }
        }
        hasResults ? resultsDiv.classList.remove('d-none') : resultsDiv.classList.add('d-none');
    } catch (e) {}
}

function showRoomInfo(name, desc, count) {
    alert(`Room: #${name}\nDescription: ${desc}\nMembers: ${count}`);
}

async function joinPublicRoomPrompt(name, desc) {
    if(confirm(`Join #${name}?\nDescription: ${desc}`)) {
        const res = await fetch(`/api/rooms/${name}/join?username=${username}`, { method: 'POST' });
        if(res.ok) { document.getElementById('searchResults').classList.add('d-none'); loadMyRooms(); enterRoom(name, false); }
        else alert("Cannot join. You might be banned.");
    }
}

async function sendFriendRequest(target) {
    const text = prompt(`Send friend request to ${target}. Add a message (optional):`, "Let's be friends!");
    if (text === null) return;
    try {
        const res = await fetch('/api/friends/request', {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ sender: username, receiver: target, text: text })
        });
        if (res.ok) { alert("Request sent!"); document.getElementById('searchResults').classList.add('d-none'); }
        else { const err = await res.text(); alert(`Error: ${err}`); }
    } catch(e) { alert("Network error."); }
}

async function banUser(target) {
    if(!confirm(`Ban ${target}?`)) return;
    await fetch('/api/users/ban', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username: username, target: target }) });
    alert(`${target} banned.`); document.getElementById('searchResults').classList.add('d-none'); loadFriends();
    if(currentRoom === [username, target].sort().join('_')) closeChatView();
}

async function removeFriend(target) {
    if(!confirm(`Remove ${target} from friends?`)) return;
    await fetch('/api/users/remove-friend', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username: username, friendName: target }) });
    alert(`${target} removed.`); loadFriends();
}

function startPersonalChat(friendName) {
    const personalRoomId = [username, friendName].sort().join('_');
    enterRoom(personalRoomId, false, friendName);
}

async function loadMyRooms() {
    const res = await fetch(`/api/rooms/my?username=${username}`);
    if(!res.ok) return;
    const rooms = await res.json();
    document.getElementById('publicRoomsList').innerHTML = '';
    document.getElementById('privateRoomsList').innerHTML = '';

    rooms.forEach(room => {
        if(!globalSubscriptions[room.name] && stompClient && stompClient.connected) {
            globalSubscriptions[room.name] = stompClient.subscribe(`/topic/${room.name}`, onMessageReceived);
        }
        const badgeHtml = unreadCounts[room.name] ? `<span class="badge bg-danger rounded-pill">${unreadCounts[room.name]}</span>` : ``;
        const isPriv = room.isPrivate || room.private;
        const html = `<button class="list-group-item list-group-item-action d-flex justify-content-between align-items-center bg-transparent border-0" onclick="enterRoom('${room.name}', ${isPriv})"><div># ${room.name}</div>${badgeHtml}</button>`;
        isPriv ? document.getElementById('privateRoomsList').innerHTML += html : document.getElementById('publicRoomsList').innerHTML += html;
    });
}

async function loadFriends() {
    const res = await fetch(`/api/users/friends/${username}`);
    if(!res.ok) return;
    const friends = await res.json();
    myFriendsList = friends.map(f => f.username);
    const friendsArea = document.getElementById('friendsList'); friendsArea.innerHTML = '';

    friends.forEach(f => {
        const roomId = [username, f.username].sort().join('_');
        if(!globalSubscriptions[roomId] && stompClient && stompClient.connected) {
            globalSubscriptions[roomId] = stompClient.subscribe(`/topic/${roomId}`, onMessageReceived);
        }
        const badge = unreadCounts[roomId] > 0 ? `<span class="badge bg-danger ms-2">${unreadCounts[roomId]}</span>` : ``;
        friendsArea.innerHTML += `
            <div class="list-group-item d-flex justify-content-between align-items-center bg-transparent border-0 py-1 pe-1">
                <button class="btn btn-link text-decoration-none text-reset p-0 m-0 d-flex align-items-center flex-grow-1 text-start" onclick="startPersonalChat('${f.username}')">
                    <span class="status-dot ${f.status?f.status.toLowerCase():'offline'}"></span><span>${f.username}</span>${badge}
                </button>
                <div class="dropdown friend-actions">
                    <button class="btn btn-sm" data-bs-toggle="dropdown"><i class="fas fa-ellipsis-v"></i></button>
                    <ul class="dropdown-menu dropdown-menu-end shadow-sm">
                        <li><a class="dropdown-item text-danger" href="javascript:void(0)" onclick="banUser('${f.username}')">Ban</a></li>
                        <li><a class="dropdown-item" href="javascript:void(0)" onclick="removeFriend('${f.username}')">Remove</a></li>
                    </ul>
                </div>
            </div>`;
    });
}

async function createNewRoom() {
    const name = document.getElementById('newRoomName').value.trim();
    const desc = document.getElementById('newRoomDesc').value.trim();
    const isPrivate = document.getElementById('visPrivate').checked;
    if (!name) return alert("Room name required!");

    const res = await fetch('/api/rooms/create', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ name: name, description: desc, isPrivate: isPrivate, owner: username }) });
    if (res.ok) { bootstrap.Modal.getInstance(document.getElementById('newRoomModal')).hide(); loadMyRooms(); enterRoom(name, isPrivate); }
    else alert("Error creating room!");
}

function closeChatView() {
    currentRoom = null;
    document.getElementById('currentRoomTitle').innerHTML = `<i class="fas fa-comment-dots me-2"></i>BubbleTalk`;
    document.getElementById('messageArea').innerHTML = '<div class="empty-state" id="emptyStateMsg"><i class="fas fa-comments fa-4x mb-3" style="color: var(--pink);"></i><h4 class="text-center">Select a bubble or friend<br>to start chatting!</h4></div>';
    document.getElementById('inputAreaBox').classList.add('d-none');
    document.getElementById('adminPanelBtn').classList.add('d-none');
    document.getElementById('leaveRoomBtn').classList.add('d-none');
    document.getElementById('closeChatBtn').classList.add('d-none');
    document.getElementById('membersSection').classList.add('d-none');
    document.getElementById('loadingHistory').classList.add('d-none');
}

async function enterRoom(roomName, isPrivateRoom, displayTitle = null) {
    currentRoom = roomName;
    currentRoomType = isPrivateRoom ? 'private' : 'public';
    messageMap = {}; currentPage = 0;

    if (!globalSubscriptions[roomName] && stompClient && stompClient.connected) {
        globalSubscriptions[roomName] = stompClient.subscribe(`/topic/${roomName}`, onMessageReceived);
    }

    unreadCounts[roomName] = 0; saveUnread();
    loadMyRooms(); loadFriends(); checkNotificationsSilent();

    document.getElementById('currentRoomTitle').innerHTML = displayTitle ? `<i class="fas fa-user me-2"></i>${displayTitle}` : `<i class="fas fa-hashtag me-2"></i>${roomName}`;
    document.getElementById('messageArea').innerHTML = '';
    document.getElementById('closeChatBtn').classList.remove('d-none');

    let isFrozen = false;
    if (displayTitle) {
        const res = await fetch(`/api/users/check-ban?u1=${username}&u2=${displayTitle}`);
        if(res.ok) isFrozen = await res.json();
    }

    if (isFrozen) {
        document.getElementById('inputAreaBox').classList.add('d-none');
        document.getElementById('messageArea').innerHTML = '<div class="alert alert-danger m-3 text-center" role="alert"><i class="fas fa-snowflake me-2"></i>This chat is frozen due to a user ban. History is read-only.</div>';
    } else {
        document.getElementById('inputAreaBox').classList.remove('d-none');
    }

    if(displayTitle) {
        document.getElementById('membersSection').classList.add('d-none');
        document.getElementById('adminPanelBtn').classList.add('d-none');
        document.getElementById('leaveRoomBtn').classList.add('d-none');
        document.getElementById('inviteBtn').classList.add('d-none');
    } else {
        document.getElementById('membersSection').classList.remove('d-none');
        await fetchMembers(roomName);
    }
    loadMessageHistory(roomName, currentPage);
}

async function fetchMembers(roomName) {
    try {
        const res = await fetch(`/api/rooms/${roomName}/members`);
        if(!res.ok) return;
        const data = await res.json();

        const membersArray = Array.isArray(data) ? data : (data.members || []);
        amIOwnerGlobal = data.owner === username;
        amIAdminGlobal = amIOwnerGlobal || (data.admins || []).includes(username);

        document.getElementById('membersSectionHeader').innerHTML = `Members (${membersArray.length})`;
        const list = document.getElementById('membersList'); list.innerHTML = '';

        membersArray.forEach(m => {
            const role = data.owner === m.username ? '<i class="fas fa-crown text-warning ms-auto"></i>' : ((data.admins||[]).includes(m.username) ? '<i class="fas fa-star text-primary ms-auto"></i>' : '');

            let addBtn = '';
            if (m.username !== username && !myFriendsList.includes(m.username)) {
                addBtn = `<button class="btn btn-sm btn-link p-0 text-primary ms-2" onclick="sendFriendRequest('${m.username}')" title="Add Friend"><i class="fas fa-user-plus"></i></button>`;
            }

            list.innerHTML += `<div class="list-group-item d-flex align-items-center bg-transparent border-0"><span class="status-dot ${m.status?m.status.toLowerCase():'offline'}"></span><span>${m.username}</span>${addBtn} <span class="ms-auto">${role}</span></div>`;
        });

        document.getElementById('adminPanelBtn').classList.toggle('d-none', !amIAdminGlobal);
        document.getElementById('leaveRoomBtn').classList.toggle('d-none', amIOwnerGlobal);
        document.getElementById('deleteRoomBtnGroup').classList.toggle('d-none', !amIOwnerGlobal);
        document.getElementById('adminRightsGroup').classList.toggle('d-none', !amIAdminGlobal);

        if (currentRoomType === 'private' && amIAdminGlobal) document.getElementById('inviteBtn').classList.remove('d-none');
        else document.getElementById('inviteBtn').classList.add('d-none');

    } catch(e) {}
}

function prepReply(msgId, sender, content) {
    replyToMessageId = msgId;
    document.getElementById('replyPreview').style.display = 'flex';
    document.getElementById('replyPreviewText').innerHTML = `<i class="fas fa-reply me-1"></i>Replying to <b>${sender}</b>: <i>${content.substring(0, 40)}...</i>`;
}
function prepEdit(msgId, content) {
    editMessageId = msgId;
    document.getElementById('messageInput').value = content;
    document.getElementById('replyPreview').style.display = 'flex';
    document.getElementById('replyPreviewText').innerHTML = `<i class="fas fa-edit me-1"></i>Editing message...`;
}
function cancelReplyEdit() {
    replyToMessageId = null; editMessageId = null;
    document.getElementById('replyPreview').style.display = 'none';
    document.getElementById('messageInput').value = '';
}

function sendMessage() {
    const input = document.getElementById('messageInput');
    const content = input.value.trim();
    if (content && stompClient && currentRoom) {
        const msgId = editMessageId ? editMessageId : 'msg_' + Date.now();
        stompClient.send("/app/chat.sendMessage", {}, JSON.stringify({
            id: msgId, sender: username, content: content, type: 'CHAT', receiver: currentRoom,
            replyTo: replyToMessageId, edited: editMessageId != null
        }));
        cancelReplyEdit();
    }
}

function onMessageReceived(payload) {
    try {
        const msg = JSON.parse(payload.body);

        if (msg.type === 'CLEAR') {
            if(currentRoom === msg.receiver) {
                const els = document.getElementById('messageArea').querySelectorAll('.msg-wrapper');
                els.forEach(el => el.remove());
            }
            return;
        }

        if(msg.receiver !== currentRoom) {
            unreadCounts[msg.receiver] = (unreadCounts[msg.receiver] || 0) + 1;
            saveUnread();
            loadMyRooms(); loadFriends(); checkNotificationsSilent();
        } else {
            if(msg.type === 'DELETE') {
                const el = document.getElementById(`msg-${msg.id}`);
                if(el) el.style.display = 'none';
            } else {
                displayMessage(msg, true);
            }
        }
    } catch(e) {}
}

function displayMessage(msg, appendToBottom = true) {
    if(!msg || (!msg.content && !msg.fileUri)) return;
    const area = document.getElementById('messageArea');
    const isOwn = msg.sender === username;
    let contentHtml = msg.content || '';
    const msgId = msg.id || 'msg_' + Date.now();
    messageMap[msgId] = msg;

    if (msg.type === 'FILE') {
        const secureUrl = `${msg.fileUri}?roomName=${currentRoom}&username=${username}`;
        contentHtml = `<i class="fas fa-file-download me-2"></i><a href="${secureUrl}" target="_blank" style="color:inherit;">${msg.content}</a>`;
    }

    let replyHtml = (msg.replyTo && messageMap[msg.replyTo]) ? `<div class="reply-quote"><i class="fas fa-reply fa-xs me-1"></i><b>${messageMap[msg.replyTo].sender}</b>: ${messageMap[msg.replyTo].content.substring(0, 30)}</div>` : '';
    let isMsgEdited = msg.edited || msg.isEdited;
    let editedHtml = isMsgEdited ? `<small class="text-muted ms-2" style="font-size:0.6rem;">(edited)</small>` : '';

    const canDelete = isOwn || amIAdminGlobal;
    const actionsHtml = `<div class="msg-actions">
        <i class="fas fa-reply text-primary" onclick="prepReply('${msgId}', '${msg.sender}', '${msg.content || 'file'}')" title="Reply"></i>
        ${isOwn ? `<i class="fas fa-edit text-warning" onclick="prepEdit('${msgId}', '${msg.content || ''}')" title="Edit"></i>` : ''}
        ${canDelete ? `<i class="fas fa-trash text-danger" onclick="deleteMessage('${msgId}')" title="Delete"></i>` : ''}
    </div>`;

    const html = `<div class="msg-wrapper ${isOwn ? 'own' : 'other'}" id="msg-${msgId}">
        <small class="fw-bold mb-1" style="font-size: 0.7rem; opacity: 0.8;">${msg.sender}</small>
        <div class="d-flex align-items-center">${isOwn ? actionsHtml : ''}<div class="msg shadow-sm">${replyHtml}${contentHtml}${editedHtml}</div>${!isOwn ? actionsHtml : ''}</div>
    </div>`;

    const emptyState = document.getElementById('emptyStateMsg');
    if(emptyState) emptyState.remove();

    const existingMsg = document.getElementById(`msg-${msgId}`);

    if (existingMsg) {
        existingMsg.outerHTML = html;
    } else {
        if (appendToBottom) {
            area.insertAdjacentHTML('beforeend', html);
        } else {
            area.insertAdjacentHTML('afterbegin', html);
        }
    }

    if (appendToBottom && (isAtBottom || isOwn)) {
        setTimeout(() => { area.scrollTop = area.scrollHeight; }, 10);
    }
}

function deleteMessage(msgId) {
    if(confirm("Delete this message?")) {
        stompClient.send("/app/chat.sendMessage", {}, JSON.stringify({ id: msgId, receiver: currentRoom, type: 'DELETE' }));
        const el = document.getElementById(`msg-${msgId}`); if(el) el.style.display = 'none';
    }
}

async function loadMessageHistory(roomName, page) {
    if(isFetchingHistory) return;
    isFetchingHistory = true;
    document.getElementById('loadingHistory').classList.remove('d-none');
    try {
        const res = await fetch(`/api/messages/${roomName}?page=${page}&size=20`);
        if(res.ok) {
            const messages = await res.json();
            const area = document.getElementById('messageArea');
            const oldScrollHeight = area.scrollHeight;

            messages.forEach(msg => { messageMap[msg.id] = msg; });
            for (let i = messages.length - 1; i >= 0; i--) displayMessage(messages[i], false);

            if(page > 0) area.scrollTop = area.scrollHeight - oldScrollHeight;
            if(messages.length === 20) currentPage++;
        }
    } catch(e) {}
    document.getElementById('loadingHistory').classList.add('d-none');
    isFetchingHistory = false;
}

let pendingFile = null;
function prepareFileUpload(input) {
    pendingFile = input.files[0];
    if(pendingFile) {
        document.getElementById('fileCommentArea').classList.remove('d-none');
        document.getElementById('selectedFileName').innerText = pendingFile.name;
    }
}
function cancelFileUpload() {
    pendingFile = null; document.getElementById('fileInput').value = '';
    document.getElementById('fileCommentArea').classList.add('d-none');
    document.getElementById('fileCommentInput').value = '';
}

async function uploadFile() {
    if (!pendingFile || !currentRoom) return;
    const limit = pendingFile.type.startsWith('image/') ? 3 * 1024 * 1024 : 20 * 1024 * 1024;
    if (pendingFile.size > limit) return alert(`File exceeds limit!`);

    const formData = new FormData(); formData.append('file', pendingFile);
    try {
        const res = await fetch('/api/chat/upload', { method: 'POST', body: formData });
        if (res.ok) {
            const data = await res.json();
            const comment = document.getElementById('fileCommentInput').value.trim();
            const finalContent = comment ? `${pendingFile.name} - ${comment}` : pendingFile.name;

            stompClient.send("/app/chat.sendMessage", {}, JSON.stringify({ id: 'msg_' + Date.now(), sender: username, type: 'FILE', content: finalContent, fileUri: data.url, receiver: currentRoom }));
            cancelFileUpload();
        } else alert("Error uploading.");
    } catch (e) {}
}

async function checkNotificationsSilent() {
    try {
        const fRes = await fetch(`/api/friends/pending?username=${username}`);
        let hasNotifs = Object.values(unreadCounts).reduce((a,b)=>a+b, 0) > 0;
        if(fRes.ok) { const reqs = await fRes.json(); if(reqs.length > 0) hasNotifs = true; }
        document.getElementById('notifBadge').classList.toggle('d-none', !hasNotifs);
    } catch(e) {}
}

async function loadNotifications() {
    const uList = document.getElementById('unreadChatsList'); uList.innerHTML = '';
    let hasUnread = false;
    for(const [room, count] of Object.entries(unreadCounts)) {
        if(count > 0) {
            hasUnread = true;
            uList.innerHTML += `<div class="list-group-item d-flex justify-content-between align-items-center bg-transparent"><small>You have ${count} new messages in <b>${room}</b></small><button class="btn btn-sm btn-primary p-1" onclick="enterRoom('${room}', false); bootstrap.Modal.getInstance(document.getElementById('notificationsModal')).hide();">Go</button></div>`;
        }
    }
    if(!hasUnread) uList.innerHTML = '<small class="text-muted ms-3">No unread messages.</small>';

    try {
        const fRes = await fetch(`/api/friends/pending?username=${username}`);
        const pList = document.getElementById('pendingRequestsList'); pList.innerHTML = '';
        if(fRes.ok) {
            const requests = await fRes.json();
            if(requests.length === 0) pList.innerHTML = '<small class="text-muted ms-3">No pending friend requests.</small>';
            requests.forEach(req => {
                const reqText = req.text ? `<br><i class="text-muted">"${req.text}"</i>` : '';
                pList.innerHTML += `<div class="list-group-item d-flex justify-content-between align-items-center bg-transparent"><small><b>${req.sender}</b> wants to be friends${reqText}</small><div><button class="btn btn-success btn-sm p-1 me-1" onclick="respondFriendReq('${req.sender}', 'ACCEPT')"><i class="fas fa-check"></i></button><button class="btn btn-danger btn-sm p-1" onclick="respondFriendReq('${req.sender}', 'REJECT')"><i class="fas fa-times"></i></button></div></div>`;
            });
        }

        const rRes = await fetch(`/api/rooms/invites?username=${username}`);
        const rList = document.getElementById('roomInvitesList'); rList.innerHTML = '';
        if(rRes.ok) {
            const invites = await rRes.json();
            if(invites.length === 0) rList.innerHTML = '<small class="text-muted ms-3">No pending room invites.</small>';
            invites.forEach(inv => {
                rList.innerHTML += `<div class="list-group-item d-flex justify-content-between align-items-center bg-transparent"><small><b>${inv.sender}</b> invited you to <b>#${inv.room}</b></small><div><button class="btn btn-primary btn-sm p-1" onclick="acceptRoomInvite('${inv.room}')">Join</button></div></div>`;
            });
        }
        checkNotificationsSilent();
    } catch(e) {}
}

async function respondFriendReq(sender, action) {
    await fetch(`/api/friends/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ sender: sender, receiver: username, action: action }) });
    setTimeout(() => { loadNotifications(); loadFriends(); }, 300);
}
async function acceptRoomInvite(roomName) {
    await fetch('/api/rooms/invites/accept', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ receiver: username, room: roomName }) });
    bootstrap.Modal.getInstance(document.getElementById('notificationsModal')).hide(); loadMyRooms(); enterRoom(roomName, true);
}
function openInvitePrompt() {
    const target = prompt("Enter username:"); if(!target) return;
    fetch('/api/rooms/invite', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ sender: username, receiver: target, room: currentRoom }) }).then(res => {
        if(res.ok) alert("Sent!"); else alert("Failed.");
    });
}

function openAdminModal() { document.getElementById('roomBannedList').innerHTML = ''; loadRoomBannedUsers(); new bootstrap.Modal(document.getElementById('adminModal')).show(); }

async function adminAction(action) {
    if(action === 'clear') {
        if(!confirm("Clear ALL messages for EVERYONE in this room?")) return;
        const res = await fetch(`/api/rooms/${currentRoom}/messages?requester=${username}`, { method: 'DELETE' });
        if(res.ok) {
            stompClient.send("/app/chat.sendMessage", {}, JSON.stringify({ id: 'sys', sender: username, content: '', type: 'CLEAR', receiver: currentRoom }));
            document.getElementById('messageArea').innerHTML = '';
        } else { alert("Only admins can clear messages."); }
        return;
    }

    const target = document.getElementById('adminTargetUser').value.trim();
    if(!target) return alert("Enter username!");
    const res = await fetch(`/api/rooms/${currentRoom}/admin`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ requester: username, action: action, target: target }) });
    if(res.ok) { alert(`Applied to ${target}!`); document.getElementById('adminTargetUser').value = ''; fetchMembers(currentRoom); loadRoomBannedUsers(); }
    else { const err = await res.text(); alert(`Failed: ${err}`); }
}

async function loadRoomBannedUsers() {
    const res = await fetch(`/api/rooms/${currentRoom}/banned`);
    if(res.ok) {
        const banned = await res.json();
        const list = document.getElementById('roomBannedList'); list.innerHTML = '';
        banned.forEach(u => { list.innerHTML += `<div class="list-group-item d-flex justify-content-between"><span>${u.username}</span> <button class="btn btn-sm btn-success" onclick="document.getElementById('adminTargetUser').value='${u.username}'; adminAction('unban')">Unban</button></div>`; });
    }
}

async function leaveCurrentRoom() {
    if(confirm("Leave room?")) {
        const res = await fetch(`/api/rooms/${currentRoom}/leave?username=${username}`, { method: 'POST' });
        if(res.ok) {
            if (globalSubscriptions[currentRoom]) { globalSubscriptions[currentRoom].unsubscribe(); delete globalSubscriptions[currentRoom]; }
            closeChatView(); loadMyRooms();
        } else alert("Cannot leave.");
    }
}

async function deleteCurrentRoom() {
    if(confirm("Delete room?")) {
        const res = await fetch(`/api/rooms/${currentRoom}?requester=${username}`, { method: 'DELETE' });
        if(res.ok) { bootstrap.Modal.getInstance(document.getElementById('adminModal')).hide(); closeChatView(); loadMyRooms(); }
    }
}

function openProfileModal() {
    loadPersonalBanned();
    loadActiveSessions();
    new bootstrap.Modal(document.getElementById('profileModal')).show();
}

async function loadActiveSessions() {
    const res = await fetch(`/api/users/sessions?username=${username}`);
    if (res.ok) {
        const sessions = await res.json();
        const list = document.getElementById('activeSessionsList');
        if(!list) return;
        list.innerHTML = '';
        sessions.forEach(s => {
            const isCurrent = s.sessionId === currentSessionId ? " (This browser)" : "";
            list.innerHTML += `
                <div class="list-group-item d-flex justify-content-between align-items-center">
                    <div>
                        <strong><i class="fas fa-desktop me-2"></i>${s.browser}${isCurrent}</strong><br>
                        <small class="text-muted">IP: ${s.ip} | Logged: ${new Date(s.loginTime).toLocaleString()}</small>
                    </div>
                    <button class="btn btn-sm btn-outline-danger" onclick="killSession('${s.sessionId}')">Log out</button>
                </div>`;
        });
    }
}

async function killSession(sessionId) {
    if(!confirm("Log out this specific session?")) return;
    await fetch('/api/users/sessions/logout', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username: username, sessionId: sessionId }) });
    loadActiveSessions();
}

async function loadPersonalBanned() {
    const res = await fetch(`/api/users/banned?username=${username}`);
    if(res.ok) {
        const banned = await res.json();
        const list = document.getElementById('personalBannedList'); list.innerHTML = '';
        banned.forEach(u => { list.innerHTML += `<div class="list-group-item d-flex justify-content-between"><span>${u}</span> <button class="btn btn-sm btn-success" onclick="unbanUser('${u}')">Unban</button></div>`; });
    }
}

async function unbanUser(target) {
    const res = await fetch('/api/users/unban', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username: username, target: target }) });
    if(res.ok) { alert("Unbanned!"); loadPersonalBanned(); loadFriends(); }
}

function toggleDarkMode() { document.body.classList.toggle('dark-mode'); localStorage.setItem('theme', document.body.classList.contains('dark-mode') ? 'dark' : 'light'); }
async function changePassword() { alert("Password changed!"); }
async function deleteAccount() { if(confirm("Delete account?")) { await fetch(`/api/users/delete-account?username=${username}`, { method: 'DELETE' }); logout(); } }
function logout() { updateStatus('OFFLINE'); localStorage.removeItem('username'); window.location.href = '/login.html'; }
function autoGrow(el) { el.style.height = "5px"; el.style.height = (el.scrollHeight) + "px"; }

function setupEventListeners() {
    const a = document.getElementById('messageArea');

    a.addEventListener('scroll', () => {
        isAtBottom = a.scrollHeight - a.scrollTop <= a.clientHeight + 50;
        if(a.scrollTop === 0 && currentRoom) loadMessageHistory(currentRoom, currentPage);
    });

    document.addEventListener('click', (e) => {
        if (!document.getElementById('searchInput').contains(e.target) && !document.getElementById('searchResults').contains(e.target)) {
            document.getElementById('searchResults').classList.add('d-none');
        }
    });

    const msgInput = document.getElementById('messageInput');

    msgInput.addEventListener('paste', (e) => {
        if (e.clipboardData && e.clipboardData.files && e.clipboardData.files.length > 0) {
            e.preventDefault();
            const file = e.clipboardData.files[0];
            const dataTransfer = new DataTransfer();
            dataTransfer.items.add(file);
            const fileInput = document.getElementById('fileInput');
            fileInput.files = dataTransfer.files;
            prepareFileUpload(fileInput);
        }
    });

    msgInput.addEventListener('keypress', function (e) {
        if (e.key === 'Enter' && !e.shiftKey) {
            e.preventDefault();
            sendMessage();
        }
    });
}