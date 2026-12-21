package com.krikbuzz.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.*;
import java.util.List;

/** All request/response shapes in one file to keep the project easy to read. */
public final class Dtos {
    private Dtos() { }

    public record SignupRequest(@NotBlank @Size(max = 80) String name,
                                @NotBlank @Email @Size(max = 160) String email,
                                @NotBlank @Size(min = 8, max = 72) String password) { }
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) { }
    public record UserDto(Long id, String name, String email, String role) { }
    public record AuthResponse(String token, UserDto user) { }

    public record PredictionRequest(@JsonAlias("innings") Integer inningsNo, @JsonAlias("over") Integer overNo, @NotBlank String bucket) { }
    public record PredictionDto(Long id, int inningsNo, int overNo, String bucket, Integer points, Integer actualRuns) { }
    public record LeaderboardEntry(int rank, Long userId, String name, long points, long correct, long scored, double accuracy) { }

    public record ChatRequest(@NotBlank @JsonAlias({"text", "content"}) String message) { }
    public record ChatDto(Long id, Long userId, String user, String message, String createdAt) { }

    public record AskRequest(@NotBlank @Size(max = 300) String question) { }
    public record AskResponse(String answer) { }

    public record SimulateRequest(Integer balls) { }

    public record BallDto(String type, long seq, String matchId, int innings, int over, int ball, int runs,
                          int totalRuns, int wickets, boolean legal, String extraType, int runsBat,
                          String striker, String bowler, boolean wicket, String dismissed, String commentary, String createdAt) { }

    public record MatchSummary(String id, String teamA, String teamAShort, String teamB, String teamBShort,
                               String status, String statusText, int currentInnings, long lastSeq) { }

    public record MatchState(String matchId, String teamA, String teamAShort, String teamB, String teamBShort,
                             int inningsNo, int innings, int round, String battingTeam, String battingShort,
                             int runs, int wickets, String overs, int maxOvers, double runRate,
                             Integer target, Double requiredRate, Integer remainingRuns, Integer remainingBalls,
                             String striker, int strikerRuns, int strikerBalls,
                             String nonStriker, int nonStrikerRuns, int nonStrikerBalls,
                             String bowler, List<String> lastSix, int partnershipRuns, int partnershipBalls,
                             List<String> recentWickets, String status, String statusText,
                             int upcomingOver, boolean predictionOpen, long lastSeq) { }

    public record OverStat(int over, int runs, int wickets) { }
    public record BatterStat(String name, int runs, int balls, int fours, int sixes) { }
    public record BowlerStat(String name, int balls, int runs, int wickets) { }
    public record MatchStats(List<OverStat> runsPerOver, List<BatterStat> batters, List<BowlerStat> bowlers,
                             int boundaries, int extras) { }

    public record SummaryDto(String matchId, int inningsNo, List<String> highlights, String source) { }
}
