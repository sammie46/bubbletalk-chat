package com.dataart.chat.repository;

import com.dataart.chat.model.ChatRoom;
import com.dataart.chat.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    Optional<ChatRoom> findByName(String name);

    List<ChatRoom> findByIsPrivateFalseAndNameContainingIgnoreCase(String name);

    boolean existsByName(String name);

    void deleteByOwner(User owner);
}