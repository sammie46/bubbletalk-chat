package com.dataart.chat.repository;

import com.dataart.chat.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    // Метод за филтриране по стая (Requirement 2.4.3)
    List<ChatMessage> findByRoomNameOrderByTimestampAsc(String roomName);

    // Метод за лични съобщения
    List<ChatMessage> findBySenderAndRecipientOrSenderAndRecipientOrderByTimestampAsc(
            String s1, String r1, String s2, String r2);
}