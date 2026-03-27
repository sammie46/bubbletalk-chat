package com.dataart.chat.service;

import com.dataart.chat.model.User;
import com.dataart.chat.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public String registerUser(User user) {
        if (userRepository.findByUsername(user.getUsername()).isPresent()) {
            return "Error: Username already exists!";
        }
        if (userRepository.findByEmail(user.getEmail()).isPresent()) {
            return "Error: Email already exists!";
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setStatus("OFFLINE");
        userRepository.save(user);
        return "Success";
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    @Transactional
    public void updateStatus(String username, String status) {
        userRepository.findByUsername(username).ifPresent(u -> {
            u.setStatus(status);
            userRepository.save(u);
        });
    }

    // ТОВА ОПРАВЯ ГРЕШКАТА ОТ СНИМКАТА ТИ:
    @Transactional
    public void addFriend(String username, String friendName) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
        User friend = userRepository.findByUsername(friendName)
                .orElseThrow(() -> new RuntimeException("Friend not found"));

        user.getFriends().add(friend);
        friend.getFriends().add(user);

        userRepository.save(user);
        userRepository.save(friend);
    }

    @Transactional
    public void removeFriend(String username, String friendName) {
        User user = userRepository.findByUsername(username).orElseThrow();
        User friend = userRepository.findByUsername(friendName).orElseThrow();
        user.getFriends().remove(friend);
        friend.getFriends().remove(user);
        userRepository.save(user);
        userRepository.save(friend);
    }

    @Transactional(readOnly = true)
    public Set<User> getUserFriends(String username) {
        return userRepository.findByUsername(username)
                .map(User::getFriends)
                .orElse(new HashSet<>());
    }

    @Transactional
    public String updatePasswordByEmail(String email, String newPassword) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            user.setPassword(passwordEncoder.encode(newPassword));
            userRepository.save(user);
            return "Success";
        }
        return "Error: User not found";
    }
}