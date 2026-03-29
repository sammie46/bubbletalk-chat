package com.dataart.chat.controller;

import com.dataart.chat.model.ChatMessage;
import com.dataart.chat.repository.ChatMessageRepository;
import com.dataart.chat.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@Controller
@RestController
public class ChatController {

    @Autowired private SimpMessagingTemplate messagingTemplate;
    @Autowired private UserService userService;
    @Autowired private ChatMessageRepository messageRepo;

    @MessageMapping("/chat.sendMessage")
    public void sendMessage(@Payload ChatMessage chatMessage) {

        if ("CLEAR".equals(chatMessage.getType())) {
            messagingTemplate.convertAndSend("/topic/" + chatMessage.getReceiver(), chatMessage);
            return;
        }

        if ("DELETE".equals(chatMessage.getType())) {
            messageRepo.findById(chatMessage.getId()).ifPresent(msg -> messageRepo.delete(msg));
        } else if (chatMessage.isEdited()) {
            messageRepo.findById(chatMessage.getId()).ifPresent(msg -> {
                msg.setContent(chatMessage.getContent());
                msg.setEdited(true);
                messageRepo.save(msg);
            });
        } else {
            if(chatMessage.getId() == null) chatMessage.setId("msg_" + System.currentTimeMillis());
            chatMessage.setTimestamp(System.currentTimeMillis());
            messageRepo.save(chatMessage);
        }

        messagingTemplate.convertAndSend("/topic/" + chatMessage.getReceiver(), chatMessage);
    }

    @MessageMapping("/chat.updateStatus")
    public void updateStatus(@Payload Map<String, String> payload) {
        userService.updateStatus(payload.get("sender"), payload.get("content"));
    }

    @GetMapping("/api/messages/{roomName}")
    public List<ChatMessage> getHistory(@PathVariable String roomName, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return messageRepo.findByReceiverOrderByTimestampAsc(roomName);
    }
}