package com.dataart.chat.controller;

import com.dataart.chat.model.Friendship;
import com.dataart.chat.repository.FriendshipRepository;
import com.dataart.chat.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired private UserService userService;
    @Autowired private FriendshipRepository friendshipRepository;

    private static final Map<String, List<Map<String, String>>> activeSessions = new ConcurrentHashMap<>();

    @GetMapping("/friends/{username}")
    public ResponseEntity<?> getFriends(@PathVariable String username) {
        List<Map<String, String>> friends = friendshipRepository.findAll().stream()
                .filter(f -> "ACCEPTED".equals(f.getStatus()) && (f.getUserOne().equals(username) || f.getUserTwo().equals(username)))
                .map(f -> f.getUserOne().equals(username) ? f.getUserTwo() : f.getUserOne())
                .distinct()
                .map(name -> Map.of("username", name))
                .collect(Collectors.toList());
        return ResponseEntity.ok(friends);
    }

    @PostMapping("/remove-friend")
    public ResponseEntity<?> removeFriend(@RequestBody Map<String, String> request) {
        String u1 = request.get("username");
        String u2 = request.get("friendName");
        friendshipRepository.findAll().stream()
                .filter(f -> (f.getUserOne().equals(u1) && f.getUserTwo().equals(u2)) ||
                        (f.getUserOne().equals(u2) && f.getUserTwo().equals(u1)))
                .forEach(f -> friendshipRepository.delete(f));
        return ResponseEntity.ok("Removed");
    }

    @PostMapping("/ban")
    public ResponseEntity<?> banUser(@RequestBody Map<String, String> request) {
        String u1 = request.get("username");
        String u2 = request.get("target");

        friendshipRepository.findAll().stream()
                .filter(f -> (f.getUserOne().equals(u1) && f.getUserTwo().equals(u2)) ||
                        (f.getUserOne().equals(u2) && f.getUserTwo().equals(u1)))
                .forEach(f -> friendshipRepository.delete(f));

        Friendship ban = new Friendship();
        ban.setUserOne(u1);
        ban.setUserTwo(u2);
        ban.setStatus("BANNED");
        friendshipRepository.save(ban);
        return ResponseEntity.ok("Banned");
    }

    @GetMapping("/banned")
    public ResponseEntity<?> getPersonalBanned(@RequestParam String username) {
        List<String> banned = friendshipRepository.findAll().stream()
                .filter(f -> f.getUserOne().equals(username) && "BANNED".equals(f.getStatus()))
                .map(Friendship::getUserTwo)
                .collect(Collectors.toList());
        return ResponseEntity.ok(banned);
    }

    @PostMapping("/unban")
    public ResponseEntity<?> unbanUser(@RequestBody Map<String, String> payload) {
        String username = payload.get("username");
        String target = payload.get("target");
        friendshipRepository.findAll().stream()
                .filter(f -> f.getUserOne().equals(username) && f.getUserTwo().equals(target) && "BANNED".equals(f.getStatus()))
                .findFirst()
                .ifPresent(f -> friendshipRepository.delete(f));
        return ResponseEntity.ok("Unbanned");
    }

    @GetMapping("/check-ban")
    public ResponseEntity<Boolean> checkBan(@RequestParam String u1, @RequestParam String u2) {
        boolean isBanned = friendshipRepository.findAll().stream()
                .anyMatch(f -> "BANNED".equals(f.getStatus()) &&
                        ((f.getUserOne().equals(u1) && f.getUserTwo().equals(u2)) ||
                                (f.getUserOne().equals(u2) && f.getUserTwo().equals(u1))));
        return ResponseEntity.ok(isBanned);
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(@RequestBody Map<String, String> request) {
        boolean success = userService.changePassword(request.get("username"), request.get("oldPassword"), request.get("newPassword"));
        return success ? ResponseEntity.ok("Password changed") : ResponseEntity.badRequest().body("Invalid old password");
    }

    @DeleteMapping("/delete-account")
    public ResponseEntity<?> deleteAccount(@RequestParam String username) {
        userService.deleteAccount(username);
        return ResponseEntity.ok("Account deleted");
    }

    @PostMapping("/login-session")
    public ResponseEntity<?> registerSession(@RequestBody Map<String, String> payload) {
        String user = payload.get("username");
        String browser = payload.get("browser");
        String ip = payload.get("ip");
        String sessionId = UUID.randomUUID().toString().substring(0, 8);

        activeSessions.putIfAbsent(user, new ArrayList<>());
        activeSessions.get(user).add(new HashMap<>(Map.of(
                "sessionId", sessionId,
                "browser", browser != null ? browser : "Unknown Browser",
                "ip", ip != null ? ip : "127.0.0.1",
                "loginTime", new Date().toString()
        )));
        return ResponseEntity.ok(sessionId);
    }

    @GetMapping("/sessions")
    public ResponseEntity<?> getSessions(@RequestParam String username) {
        return ResponseEntity.ok(activeSessions.getOrDefault(username, new ArrayList<>()));
    }

    @PostMapping("/sessions/logout")
    public ResponseEntity<?> logoutSession(@RequestBody Map<String, String> payload) {
        String user = payload.get("username");
        String sessionId = payload.get("sessionId");
        if (activeSessions.containsKey(user)) {
            activeSessions.get(user).removeIf(s -> s.get("sessionId").equals(sessionId));
        }
        return ResponseEntity.ok("Session invalidated");
    }
}