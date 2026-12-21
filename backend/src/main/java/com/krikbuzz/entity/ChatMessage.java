package com.krikbuzz.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name = "chat_messages") @Getter @Setter @NoArgsConstructor
public class ChatMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String matchId;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "user_id") private User user;
    private String content;
    private Instant createdAt = Instant.now();
}
