package com.krikbuzz.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name = "balls") @Getter @Setter @NoArgsConstructor
public class Ball {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String matchId;
    private long seq;
    private int inningsNo, overNo, ballNo;
    @Column(name = "is_legal") private boolean legal;
    private String striker, nonStriker, bowler, curStriker, curNonStriker;
    private int runsBat;
    private String extraType;
    private int extraRuns, delta;
    @Column(name = "is_wicket") private boolean wicket;
    private String dismissed;
    private int totalRuns, totalWickets;
    private Instant createdAt = Instant.now();
}
