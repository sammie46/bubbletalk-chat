package com.dataart.chat.service;

import com.dataart.chat.model.ChatRoom;
import com.dataart.chat.model.User;
import com.dataart.chat.repository.ChatRoomRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatRoomService {

    @Autowired private ChatRoomRepository chatRoomRepository;

    @Transactional
    public void kickUser(Long roomId, String targetUsername, String adminUsername) {
        ChatRoom room = chatRoomRepository.findById(roomId).orElseThrow();
        if (isAdmin(room, adminUsername)) {
            room.getMembers().removeIf(u -> u.getUsername().equals(targetUsername));
            chatRoomRepository.save(room);
        }
    }

    @Transactional
    public void banUserFromRoom(Long roomId, String targetUsername, String adminUsername) {
        ChatRoom room = chatRoomRepository.findById(roomId).orElseThrow();
        if (isAdmin(room, adminUsername)) {
            room.getBannedUsernames().add(targetUsername);
            room.getMembers().removeIf(u -> u.getUsername().equals(targetUsername));
            chatRoomRepository.save(room);
        }
    }

    public boolean isAdmin(ChatRoom room, String username) {
        return room.getOwner().getUsername().equals(username) || room.getAdmins().contains(username);
    }
}