package com.dataart.chat.controller;

import com.dataart.chat.model.User;
import com.dataart.chat.repository.UserRepository;
import com.dataart.chat.repository.FriendshipRepository;
import com.dataart.chat.model.Friendship;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/friends")
public class FriendController {

    @Autowired private UserRepository userRepository;
    @Autowired private FriendshipRepository friendshipRepository;

    @GetMapping("/search")
    public List<String> searchUsers(@RequestParam String query) {
        String lowerQuery = query.toLowerCase();
        return userRepository.findAll().stream()
                .filter(u ->
                        (u.getUsername() != null && u.getUsername().toLowerCase().contains(lowerQuery)) ||
                                (u.getEmail() != null && u.getEmail().toLowerCase().contains(lowerQuery))
                )
                .map(User::getUsername)
                .collect(Collectors.toList());
    }

    @PostMapping("/request")
    public ResponseEntity<?> sendRequest(@RequestBody Map<String, String> payload) {
        String sender = payload.get("sender");
        String receiver = payload.get("receiver");

        boolean exists = friendshipRepository.findAll().stream()
                .anyMatch(f -> (f.getUserOne().equals(sender) && f.getUserTwo().equals(receiver)) ||
                        (f.getUserOne().equals(receiver) && f.getUserTwo().equals(sender)));

        if (exists) return ResponseEntity.badRequest().body("Already exists");

        Friendship f = new Friendship();
        f.setUserOne(sender);
        f.setUserTwo(receiver);
        f.setStatus("PENDING");
        f.setText(payload.get("text"));
        friendshipRepository.save(f);
        return ResponseEntity.ok("Request sent");
    }

    @GetMapping("/pending")
    public List<Map<String, String>> getPendingRequests(@RequestParam String username) {
        return friendshipRepository.findAll().stream()
                .filter(f -> f.getUserTwo().equals(username) && "PENDING".equals(f.getStatus()))
                .map(f -> Map.of("sender", f.getUserOne(), "text", f.getText() != null ? f.getText() : ""))
                .collect(Collectors.toList());
    }

    @PostMapping("/respond")
    public ResponseEntity<?> respondRequest(@RequestBody Map<String, String> payload) {
        String sender = payload.get("sender");
        String receiver = payload.get("receiver");
        String action = payload.get("action");

        Friendship request = friendshipRepository.findAll().stream()
                .filter(f -> f.getUserOne().equals(sender) && f.getUserTwo().equals(receiver) && "PENDING".equals(f.getStatus()))
                .findFirst().orElse(null);

        if (request != null) {
            if ("ACCEPT".equals(action)) {
                request.setStatus("ACCEPTED");
                friendshipRepository.save(request);

                User u1 = userRepository.findByUsername(sender).orElseThrow();
                User u2 = userRepository.findByUsername(receiver).orElseThrow();
                u1.getFriends().add(u2);
                u2.getFriends().add(u1);
                userRepository.save(u1);
                userRepository.save(u2);

            } else {
                friendshipRepository.delete(request);
            }
        }
        return ResponseEntity.ok("Responded");
    }
}