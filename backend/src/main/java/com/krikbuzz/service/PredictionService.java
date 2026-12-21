package com.krikbuzz.service;

import com.krikbuzz.dto.Dtos.*;
import com.krikbuzz.entity.*;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.*;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.service.score.PredictionScorer;
import com.krikbuzz.websocket.EventBus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

@Service
public class PredictionService {
    private final PredictionRepository predictions;
    private final MatchRepository matches;
    private final BallRepository balls;
    private final UserRepository users;
    private final EventBus bus;
    private final int maxOvers;

    public PredictionService(PredictionRepository predictions, MatchRepository matches, BallRepository balls,
                             UserRepository users, EventBus bus, @Value("${app.simulator.overs}") int maxOvers) {
        this.predictions = predictions; this.matches = matches; this.balls = balls;
        this.users = users; this.bus = bus; this.maxOvers = maxOvers;
    }

    /**
     * The match row is locked FOR UPDATE, the same row a new ball must lock. So either this prediction commits
     * before the ball (valid) or the ball commits first and the over is locked. No in-between state.
     * UNIQUE(user, match, innings, over) blocks duplicates even from simultaneous requests.
     */
    @Transactional
    public PredictionDto submit(AuthUser auth, String matchId, PredictionRequest req) {
        if (!PredictionScorer.BUCKETS.contains(req.bucket()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "bucket must be one of 0-5, 6-10, 11+");
        CricketMatch m = matches.lockById(matchId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        int innings = req.inningsNo() == null ? m.getCurrentInnings() : req.inningsNo();
        int over = req.overNo() == null ? m.getUpcomingOver() : req.overNo();
        if (innings < m.getCurrentInnings() || (innings == m.getCurrentInnings() && over < m.getUpcomingOver()))
            throw new ApiException(HttpStatus.LOCKED, "This over has already started. Predictions are locked.");
        if (innings != m.getCurrentInnings() || over != m.getUpcomingOver() || over >= maxOvers)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only the upcoming over can be predicted.");
        Prediction p = new Prediction();
        p.setUser(users.getReferenceById(auth.id()));       // user comes from the JWT, never from the body
        p.setMatchId(matchId); p.setInningsNo(innings); p.setOverNo(over); p.setBucket(req.bucket());
        try { predictions.saveAndFlush(p); }
        catch (DataIntegrityViolationException e) { throw new ApiException(HttpStatus.CONFLICT, "You already predicted this over."); }
        return toDto(p);
    }

    /** Called when an over (or the innings) ends. Idempotent: only unscored predictions are touched. */
    @Transactional
    public void scoreOver(String matchId, int innings, int over) {
        int actual = balls.findByMatchIdAndInningsNoAndOverNo(matchId, innings, over).stream().mapToInt(Ball::getDelta).sum();
        for (Prediction p : predictions.findByMatchIdAndInningsNoAndOverNoAndPointsIsNull(matchId, innings, over)) {
            p.setPoints(PredictionScorer.points(p.getBucket(), actual));
            p.setActualRuns(actual);
            p.setScoredAt(Instant.now());
        }
        bus.afterCommit(() -> bus.publish(Map.of("type", "leaderboard", "matchId", matchId)));
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntry> leaderboard(String matchId) {
        List<LeaderboardEntry> out = new ArrayList<>();
        int rank = 1;
        for (Object[] r : predictions.leaderboard(matchId)) {
            long scored = ((Number) r[4]).longValue(), correct = ((Number) r[3]).longValue();
            out.add(new LeaderboardEntry(rank++, ((Number) r[0]).longValue(), (String) r[1], ((Number) r[2]).longValue(),
                    correct, scored, scored == 0 ? 0 : Math.round(correct * 1000.0 / scored) / 10.0));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<PredictionDto> mine(String matchId, Long userId) {
        return predictions.findByMatchIdAndUserIdOrderByIdDesc(matchId, userId).stream().limit(20).map(PredictionService::toDto).toList();
    }

    private static PredictionDto toDto(Prediction p) {
        return new PredictionDto(p.getId(), p.getInningsNo(), p.getOverNo(), p.getBucket(), p.getPoints(), p.getActualRuns());
    }
}
