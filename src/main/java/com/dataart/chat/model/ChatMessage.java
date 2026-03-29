package com.dataart.chat.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
@Table(name = "chat_messages")
public class ChatMessage {
    @Id
    private String id;

    private String sender;
    private String receiver;

    @Column(length = 3000)
    private String content;

    @Column(name = "msg_type")
    private String type;

    private String fileUri;
    private String replyTo;

    private boolean edited;

    @Column(name = "msg_timestamp")
    private long timestamp;
}