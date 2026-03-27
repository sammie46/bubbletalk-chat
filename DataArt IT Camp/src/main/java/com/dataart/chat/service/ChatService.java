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

    // ТОВА Е МЕТОДЪТ, КОЙТО ТИ ЛИПСВА:
    public List<ChatMessage> getMessagesByRoom(String roomName) {
        return messageRepository.findByRoomNameOrderByTimestampAsc(roomName);
    }

    public List<ChatMessage> getMessagesByRecipient(String sender, String recipient) {
        // За личните съобщения (Requirement 2.5.1)
        return messageRepository.findBySenderAndRecipientOrSenderAndRecipientOrderByTimestampAsc(
                sender, recipient, recipient, sender);
    }
}