package com.dataart.chat.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.*;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class ChatRoom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name;
    private String description;
    private boolean isPrivate = false;

    @ManyToOne
    private User owner;

    @ManyToMany
    @JoinTable(name = "room_members")
    private Set<User> members = new HashSet<>();

    @ElementCollection
    private Set<String> admins = new HashSet<>();

    @ElementCollection
    private Set<String> bannedUsernames = new HashSet<>();

    @ElementCollection
    private Map<String, String> banHistory = new HashMap<>();

    public int getMemberCount() { return members.size(); }
}