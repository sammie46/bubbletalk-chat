package com.dataart.chat.controller;

import com.dataart.chat.model.ChatMessage;
import com.dataart.chat.service.ChatService;
import com.dataart.chat.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.*;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@Controller
public class ChatController {

    @Autowired private ChatService chatService;
    @Autowired private UserService userService;
    @Autowired private SimpMessagingTemplate messagingTemplate;

    // Публично съобщение в конкретна стая
    @MessageMapping("/chat.sendMessage/{room}")
    @SendTo("/topic/room.{room}")
    public ChatMessage sendMessage(@DestinationVariable String room, ChatMessage msg) {
        msg.setRecipient(null); // Публично
        return chatService.saveMessage(msg);
    }

    // AFK / Online Статус Update (Requirement 2.2.2)
    @MessageMapping("/user.updateStatus")
    public void updateStatus(@Payload Map<String, String> payload) {
        String username = payload.get("username");
        String status = payload.get("status");
        userService.updateStatus(username, status);
        // Пращаме до всички, за да видят новия статус (зелена/жълта точка)
        messagingTemplate.convertAndSend("/topic/public", payload);
    }

    @MessageMapping("/chat.addUser")
    @SendTo("/topic/public")
    public ChatMessage addUser(ChatMessage msg, SimpMessageHeaderAccessor header) {
        header.getSessionAttributes().put("username", msg.getSender());
        userService.updateStatus(msg.getSender(), "ONLINE");
        return msg;
    }

    @GetMapping("/api/chat/history/{room}")
    @ResponseBody
    public List<ChatMessage> getHistory(@PathVariable String room) {
        return chatService.getMessagesByRoom(room);
    }
}