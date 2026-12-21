package com.krikbuzz.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Table(name = "matches") @Getter @Setter @NoArgsConstructor
public class CricketMatch {
    @Id private String id;
    @Column(name = "team_a") private String teamA;
    @Column(name = "team_a_short") private String teamAShort;
    @Column(name = "team_b") private String teamB;
    @Column(name = "team_b_short") private String teamBShort;
    private String status, statusText;
    private int currentInnings;
    private int upcomingOver;
    private Integer targetRuns;
    private long lastSeq;
}
