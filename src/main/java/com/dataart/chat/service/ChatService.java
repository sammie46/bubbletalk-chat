package com.dataart.chat.service;

import com.dataart.chat.model.ChatMessage;
import com.dataart.chat.repository.ChatMessageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class ChatService {

    @Autowired
    private ChatMessageRepository messageRepository;

    @Transactional
    public ChatMessage saveMessage(ChatMessage message) {
        return messageRepository.save(message);
    }

    public List<ChatMessage> getMessagesByRoom(String roomName) {
        return messageRepository.findByReceiverOrderByTimestampAsc(roomName);
    }

    public List<ChatMessage> getPersonalMessages(String user1, String user2) {

        return messageRepository.findBySenderAndReceiverOrReceiverAndSenderOrderByTimestampAsc(
                user1, user2, user1, user2);
    }
}