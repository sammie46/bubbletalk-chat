package com.dataart.chat.controller;

import com.dataart.chat.model.ChatRoom;
import com.dataart.chat.model.User;
import com.dataart.chat.model.ChatMessage;
import com.dataart.chat.repository.ChatRoomRepository;
import com.dataart.chat.repository.UserRepository;
import com.dataart.chat.repository.ChatMessageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/rooms")
public class ChatRoomController {

    @Autowired private ChatRoomRepository roomRepo;
    @Autowired private UserRepository userRepo;
    @Autowired private ChatMessageRepository messageRepo;

    private static List<Map<String, String>> roomInvites = new ArrayList<>();

    @GetMapping("/catalog")
    public List<ChatRoom> getCatalog(@RequestParam(defaultValue = "") String search) {
        return roomRepo.findByIsPrivateFalseAndNameContainingIgnoreCase(search);
    }

    @GetMapping("/my")
    public List<ChatRoom> getMyRooms(@RequestParam String username) {
        return roomRepo.findAll().stream()
                .filter(room -> room.getMembers() != null && room.getMembers().stream()
                        .anyMatch(member -> member.getUsername().equals(username)))
                .collect(Collectors.toList());
    }

    @PostMapping("/create")
    public ResponseEntity<?> createRoom(@RequestBody Map<String, Object> payload) {
        try {
            String name = (String) payload.get("name");
            if (name == null || name.trim().isEmpty()) return ResponseEntity.badRequest().body("Name is required!");
            if (roomRepo.existsByName(name)) return ResponseEntity.badRequest().body("Name is taken!");

            ChatRoom room = new ChatRoom();
            room.setName(name);
            room.setDescription((String) payload.get("description"));
            room.setPrivate(Boolean.parseBoolean(String.valueOf(payload.get("isPrivate"))));

            String ownerName = (String) payload.get("owner");
            User owner = userRepo.findByUsername(ownerName).orElse(null);
            room.setOwner(owner);

            if (room.getMembers() == null) room.setMembers(new HashSet<>());
            if (room.getAdmins() == null) room.setAdmins(new HashSet<>());
            if (room.getBannedUsernames() == null) room.setBannedUsernames(new HashSet<>());
            if (room.getBanHistory() == null) room.setBanHistory(new HashMap<>());

            room.getMembers().add(owner);
            room.getAdmins().add(ownerName);
            roomRepo.save(room);
            return ResponseEntity.ok(room);
        } catch (Exception e) { return ResponseEntity.internalServerError().body("Error"); }
    }

    @DeleteMapping("/{roomName}")
    public ResponseEntity<?> deleteRoom(@PathVariable String roomName, @RequestParam String requester) {
        ChatRoom room = roomRepo.findByName(roomName).orElseThrow();
        if (room.getOwner() == null || !room.getOwner().getUsername().equals(requester)) {
            return ResponseEntity.status(403).body("Only owner can delete the room");
        }

        List<ChatMessage> msgs = messageRepo.findByReceiverOrderByTimestampAsc(roomName);
        for (ChatMessage msg : msgs) {
            if ("FILE".equals(msg.getType()) && msg.getFileUri() != null) {
                try {
                    String fileName = msg.getFileUri().substring(msg.getFileUri().lastIndexOf("/") + 1);
                    java.nio.file.Path filePath = java.nio.file.Paths.get("uploads/" + fileName);
                    java.nio.file.Files.deleteIfExists(filePath);
                } catch (Exception e) { System.out.println("Could not delete file: " + e.getMessage()); }
            }
        }
        messageRepo.deleteAll(msgs);
        roomRepo.delete(room);
        return ResponseEntity.ok("Deleted");
    }

    @GetMapping("/{roomName}/members")
    public ResponseEntity<?> getMembers(@PathVariable String roomName) {
        ChatRoom room = roomRepo.findByName(roomName).orElseThrow();
        Map<String, Object> response = new HashMap<>();
        response.put("members", room.getMembers() != null ? room.getMembers() : new HashSet<>());
        response.put("owner", room.getOwner() != null ? room.getOwner().getUsername() : "");
        response.put("admins", room.getAdmins() != null ? room.getAdmins() : new HashSet<>());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{roomName}/join")
    public ResponseEntity<?> joinRoom(@PathVariable String roomName, @RequestParam String username) {
        ChatRoom room = roomRepo.findByName(roomName).orElseThrow();
        if(room.getBannedUsernames() != null && room.getBannedUsernames().contains(username)) {
            return ResponseEntity.status(403).body("Banned from room.");
        }
        User user = userRepo.findByUsername(username).orElseThrow();
        if(room.getMembers() == null) room.setMembers(new HashSet<>());
        room.getMembers().add(user);
        roomRepo.save(room);
        return ResponseEntity.ok("Joined");
    }

    @PostMapping("/{roomName}/leave")
    public ResponseEntity<?> leaveRoom(@PathVariable String roomName, @RequestParam String username) {
        ChatRoom room = roomRepo.findByName(roomName).orElseThrow();
        if (room.getOwner() != null && room.getOwner().getUsername().equals(username)) {
            return ResponseEntity.badRequest().body("Owner cannot leave");
        }
        User userToLeave = room.getMembers().stream().filter(m -> m.getUsername().equals(username)).findFirst().orElse(null);
        if (userToLeave != null) {
            room.getMembers().remove(userToLeave);
            roomRepo.save(room);
        }
        return ResponseEntity.ok("Left");
    }

    @DeleteMapping("/{roomName}/messages")
    public ResponseEntity<?> clearMessages(@PathVariable String roomName, @RequestParam String requester) {
        ChatRoom room = roomRepo.findByName(roomName).orElseThrow();
        boolean isOwner = room.getOwner() != null && room.getOwner().getUsername().equals(requester);
        boolean isAdmin = isOwner || (room.getAdmins() != null && room.getAdmins().contains(requester));

        if (!isAdmin) return ResponseEntity.status(403).body("Not an admin");

        List<ChatMessage> msgs = messageRepo.findByReceiverOrderByTimestampAsc(roomName);
        messageRepo.deleteAll(msgs);
        return ResponseEntity.ok("Cleared");
    }

    @PostMapping("/{roomName}/admin")
    public ResponseEntity<?> adminAction(@PathVariable String roomName, @RequestBody Map<String, String> payload) {
        String requester = payload.get("requester");
        String action = payload.get("action");
        String target = payload.get("target");

        ChatRoom room = roomRepo.findByName(roomName).orElseThrow();
        boolean isOwner = room.getOwner() != null && room.getOwner().getUsername().equals(requester);
        boolean isAdmin = isOwner || (room.getAdmins() != null && room.getAdmins().contains(requester));

        if (!isAdmin) return ResponseEntity.status(403).body("Not an admin");

        if (room.getOwner() != null && room.getOwner().getUsername().equals(target)) {
            return ResponseEntity.badRequest().body("Cannot modify owner");
        }

        User targetUser = room.getMembers().stream().filter(m -> m.getUsername().equals(target)).findFirst().orElse(null);

        if ("remove".equals(action)) {
            if (targetUser != null) room.getMembers().remove(targetUser);
        } else if ("ban".equals(action)) {
            if (targetUser != null) room.getMembers().remove(targetUser);
            if (room.getBannedUsernames() == null) room.setBannedUsernames(new HashSet<>());
            if (room.getBanHistory() == null) room.setBanHistory(new HashMap<>());
            room.getBannedUsernames().add(target);
            room.getBanHistory().put(target, requester);
        } else if ("unban".equals(action)) {
            if (room.getBannedUsernames() != null) room.getBannedUsernames().remove(target);
            if (room.getBanHistory() != null) room.getBanHistory().remove(target);
        } else if ("toggle_admin".equals(action)) {

            boolean targetIsAdmin = room.getAdmins() != null && room.getAdmins().contains(target);

            if (!isOwner && !targetIsAdmin) {
                return ResponseEntity.status(403).body("Only the owner can grant admin status to new members.");
            }

            if (room.getAdmins() == null) room.setAdmins(new HashSet<>());
            if (targetIsAdmin) room.getAdmins().remove(target);
            else room.getAdmins().add(target);
        }
        roomRepo.save(room);
        return ResponseEntity.ok("Success");
    }

    @GetMapping("/{roomName}/banned")
    public ResponseEntity<?> getRoomBanned(@PathVariable String roomName) {
        ChatRoom room = roomRepo.findByName(roomName).orElseThrow();
        Map<String, String> history = room.getBanHistory() != null ? room.getBanHistory() : new HashMap<>();
        List<Map<String, String>> result = new ArrayList<>();
        if (room.getBannedUsernames() != null) {
            for (String user : room.getBannedUsernames()) {
                Map<String, String> info = new HashMap<>();
                info.put("username", user);
                info.put("bannedBy", history.getOrDefault(user, "Unknown Admin"));
                result.add(info);
            }
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/invite")
    public ResponseEntity<?> inviteUser(@RequestBody Map<String, String> payload) {
        roomInvites.add(payload);
        return ResponseEntity.ok("Invited");
    }
    @GetMapping("/invites")
    public List<Map<String, String>> getInvites(@RequestParam String username) {
        return roomInvites.stream().filter(i -> i.get("receiver").equals(username)).collect(Collectors.toList());
    }
    @PostMapping("/invites/accept")
    public ResponseEntity<?> acceptInvite(@RequestBody Map<String, String> payload) {
        String roomName = payload.get("room");
        String username = payload.get("receiver");
        ChatRoom room = roomRepo.findByName(roomName).orElseThrow();
        User user = userRepo.findByUsername(username).orElseThrow();
        if (room.getMembers() == null) room.setMembers(new HashSet<>());
        room.getMembers().add(user);
        roomRepo.save(room);
        roomInvites.removeIf(i -> i.get("room").equals(roomName) && i.get("receiver").equals(username));
        return ResponseEntity.ok("Accepted");
    }
}