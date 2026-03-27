package com.dataart.chat.event;

import com.dataart.chat.model.User;
import com.dataart.chat.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Component
public class WebSocketEventListener {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SimpMessageSendingOperations messagingTemplate;

    @EventListener
    public void handleWebSocketConnectListener(SessionConnectEvent event) {
        // Логика при свързване (може да се добави по-късно за по-прецизен статус)
        System.out.println("Received a new web socket connection");
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String username = (String) headerAccessor.getSessionAttributes().get("username");

        if (username != null) {
            System.out.println("User Disconnected: " + username);

            // Променяме статуса в базата на OFFLINE
            userRepository.findByUsername(username).ifPresent(user -> {
                user.setStatus("OFFLINE");
                userRepository.save(user);

                // Изпращаме съобщение до всички, че потребителят е излязъл
                messagingTemplate.convertAndSend("/topic/public", username + " has left the chat.");
            });
        }
    }
}