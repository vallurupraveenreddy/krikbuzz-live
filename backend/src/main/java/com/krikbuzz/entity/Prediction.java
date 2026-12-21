package com.krikbuzz.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name = "predictions") @Getter @Setter @NoArgsConstructor
public class Prediction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "user_id") private User user;
    private String matchId;
    private int inningsNo, overNo;
    private String bucket;
    private Integer points, actualRuns;
    private Instant scoredAt;
    private Instant createdAt = Instant.now();
}
