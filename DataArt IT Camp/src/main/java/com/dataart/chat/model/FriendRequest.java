package com.dataart.chat.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class FriendRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String sender;
    private String receiver;
    private String status = "PENDING"; // PENDING, ACCEPTED, REJECTED
    private String message; // Optional text (Requirement 2.3.2)
}