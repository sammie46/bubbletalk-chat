package com.dataart.chat.service;

import com.dataart.chat.model.Friendship;
import com.dataart.chat.model.User;
import com.dataart.chat.repository.ChatRoomRepository;
import com.dataart.chat.repository.FriendshipRepository;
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

    @Autowired private UserRepository userRepository;
    @Autowired private FriendshipRepository friendshipRepository;
    @Autowired private ChatRoomRepository chatRoomRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    public String registerUser(User user) {
        if (userRepository.findByUsername(user.getUsername()).isPresent()) return "Error: Username exists!";
        if (userRepository.findByEmail(user.getEmail()).isPresent()) return "Error: Email exists!";
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setStatus("OFFLINE");
        userRepository.save(user);
        return "Success";
    }

    @Transactional
    public boolean changePassword(String username, String oldPassword, String newPassword) {
        return userRepository.findByUsername(username)
                .filter(u -> passwordEncoder.matches(oldPassword, u.getPassword()))
                .map(u -> {
                    u.setPassword(passwordEncoder.encode(newPassword));
                    userRepository.save(u);
                    return true;
                }).orElse(false);
    }

    @Transactional
    public void deleteAccount(String username) {
        User user = userRepository.findByUsername(username).orElseThrow();
        chatRoomRepository.deleteByOwner(user);
        userRepository.delete(user);
    }

    @Transactional
    public void updateStatus(String username, String status) {
        userRepository.findByUsername(username).ifPresent(u -> {
            u.setStatus(status);
            userRepository.save(u);
        });
    }

    public List<User> getAllUsers() { return userRepository.findAll(); }
    public Optional<User> findByUsername(String username) { return userRepository.findByUsername(username); }

    @Transactional(readOnly = true)
    public Set<User> getUserFriends(String username) {
        return userRepository.findByUsername(username).map(User::getFriends).orElse(new HashSet<>());
    }

    @Transactional
    public void removeFriend(String username, String friendName) {

        friendshipRepository.findExisting(username, friendName).ifPresent(friendshipRepository::delete);

        User user = userRepository.findByUsername(username).orElse(null);
        User friend = userRepository.findByUsername(friendName).orElse(null);
        if (user != null && friend != null) {
            user.getFriends().remove(friend);
            friend.getFriends().remove(user);
            userRepository.save(user);
            userRepository.save(friend);
        }
    }

    @Transactional
    public void banUser(String username, String targetUsername) {
        Friendship friendship = friendshipRepository.findExisting(username, targetUsername)
                .orElse(new Friendship());

        friendship.setUserOne(username);
        friendship.setUserTwo(targetUsername);
        friendship.setStatus("BANNED");
        friendship.setBannedBy(username);

        friendshipRepository.save(friendship);

        removeFriend(username, targetUsername);
    }
}