package com.dataart.chat.controller;

import com.dataart.chat.model.User;
import com.dataart.chat.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {

    @Autowired
    private UserService userService;

    @GetMapping("/all")
    public List<User> getAllUsers() {
        return userService.getAllUsers();
    }

    @GetMapping("/friends/{username}")
    public Set<User> getFriends(@PathVariable String username) {
        return userService.getUserFriends(username);
    }

    @PostMapping("/add-friend")
    public void addFriend(@RequestBody Map<String, String> request) {
        String username = request.get("username");
        String friendName = request.get("friendName");
        userService.addFriend(username, friendName);
    }

    @PostMapping("/remove-friend")
    public void removeFriend(@RequestBody Map<String, String> request) {
        String username = request.get("username");
        String friendName = request.get("friendName");
        userService.removeFriend(username, friendName);
    }
}