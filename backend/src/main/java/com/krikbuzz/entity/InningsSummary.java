package com.krikbuzz.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Table(name = "innings_summaries") @Getter @Setter @NoArgsConstructor
public class InningsSummary {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String matchId;
    private int inningsNo;
    @Column(name = "highlight_1") private String highlight1;
    @Column(name = "highlight_2") private String highlight2;
    @Column(name = "highlight_3") private String highlight3;
    private String source;
}
