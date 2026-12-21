package com.krikbuzz.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Table(name = "ai_commentaries") @Getter @Setter @NoArgsConstructor
public class Commentary {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private Long ballId;
    private String text;
    private String source;   // AI or FALLBACK
}
