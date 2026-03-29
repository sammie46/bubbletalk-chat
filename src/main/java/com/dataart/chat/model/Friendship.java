package com.dataart.chat.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
@Table(name = "chat_friendships")
public class Friendship {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String userOne;
    private String userTwo;
    private String status;

    @Column(name = "req_text", length = 500)
    private String text;

    private String bannedBy;
}