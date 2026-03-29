package com.dataart.chat.repository;

import com.dataart.chat.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, String> {

    List<ChatMessage> findByReceiverOrderByTimestampAsc(String receiver);

    List<ChatMessage> findBySenderAndReceiverOrReceiverAndSenderOrderByTimestampAsc(
            String s1, String r1, String r2, String s2);

    void deleteByReceiver(String receiver);
}