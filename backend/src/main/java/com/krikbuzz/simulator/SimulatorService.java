package com.krikbuzz.simulator;

import com.krikbuzz.ai.SummaryService;
import com.krikbuzz.dto.Dtos.BallDto;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.CricketMatch;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.service.BallService;
import com.krikbuzz.service.PredictionService;
import com.krikbuzz.service.score.Delivery;
import com.krikbuzz.service.score.Delivery.ExtraType;
import com.krikbuzz.service.score.InningsState;
import com.krikbuzz.service.score.Outcome;
import com.krikbuzz.util.Teams;
import com.krikbuzz.websocket.EventBus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Generates ONE delivery per call. The whole step runs in one transaction that first locks the match row,
 * and the innings state is rebuilt from stored balls each time. So even if two instances (or the admin
 * endpoint) call step() at once, they are serialised by MySQL and can never create duplicate balls.
 */
@Service
public class SimulatorService {
    public static final String MATCH_ID = "demo";
    private final MatchRepository matches;
    private final BallRepository balls;
    private final BallService ballService;
    private final PredictionService predictions;
    private final SummaryService summaries;
    private final EventBus bus;
    private final int maxOvers;

    public SimulatorService(MatchRepository matches, BallRepository balls, BallService ballService,
                            PredictionService predictions, SummaryService summaries, EventBus bus,
                            @Value("${app.simulator.overs}") int maxOvers) {
        this.matches = matches; this.balls = balls; this.ballService = ballService;
        this.predictions = predictions; this.summaries = summaries; this.bus = bus; this.maxOvers = maxOvers;
    }

    /** @return the generated ball, or null during the short break after a match result. */
    @Transactional
    public BallDto step() {
        CricketMatch m = matches.lockById(MATCH_ID).orElseThrow();
        int inn = m.getCurrentInnings();
        List<Ball> existing = balls.findByMatchIdAndInningsNoOrderBySeqAsc(MATCH_ID, inn);

        if (existing.isEmpty() && m.getStatusText() != null && m.getStatusText().startsWith("RESULT: ")) {
            Instant last = balls.findTopByMatchIdOrderBySeqDesc(MATCH_ID).map(Ball::getCreatedAt).orElse(Instant.EPOCH);
            if (Duration.between(last, Instant.now()).getSeconds() < 15) return null;   // show the result for 15s
        }
        if (existing.isEmpty()) m.setStatusText("Live");

        // Rebuild the innings from stored deliveries
        InningsState st = new InningsState(Teams.batting(inn), maxOvers);
        for (Ball b : existing)
            st.apply(new Delivery(b.getRunsBat(), ExtraType.valueOf(b.getExtraType()), b.getExtraRuns(), b.isWicket()));
        Integer target = inn % 2 == 0 ? m.getTargetRuns() : null;

        Delivery d = randomDelivery();
        String bowler = Teams.bowler(inn, st.getOver());
        Outcome o = st.apply(d);

        Ball b = new Ball();
        b.setMatchId(MATCH_ID); b.setInningsNo(inn); b.setOverNo(o.overNo()); b.setBallNo(o.ballNo());
        b.setLegal(o.legal()); b.setStriker(o.striker()); b.setNonStriker(o.nonStriker()); b.setBowler(bowler);
        b.setCurStriker(o.curStriker()); b.setCurNonStriker(o.curNonStriker());
        b.setRunsBat(d.extraType() == ExtraType.BYE || d.extraType() == ExtraType.LEG_BYE || d.extraType() == ExtraType.WIDE ? 0 : d.runsBat());
        b.setExtraType(d.extraType().name()); b.setExtraRuns(d.extraRuns()); b.setDelta(o.delta());
        b.setWicket(o.wicket()); b.setDismissed(o.dismissed());
        b.setTotalRuns(o.totalRuns()); b.setTotalWickets(o.totalWickets());
        BallDto dto = ballService.record(b);

        boolean inningsOver = st.isOver(target);
        if (o.overCompleted() || inningsOver) predictions.scoreOver(MATCH_ID, inn, o.overNo());
        if (inningsOver) finishInnings(m, inn, st);
        return dto;
    }

    private void finishInnings(CricketMatch m, int inn, InningsState st) {
        int runs = st.getRuns(), wkts = st.getWickets();
        if (inn % 2 == 1) {
            m.setTargetRuns(runs + 1);
            m.setStatusText(m.getTeamB() + " need " + (runs + 1) + " to win");
        } else {
            int target = m.getTargetRuns() == null ? runs + 1 : m.getTargetRuns();
            String result = runs >= target ? m.getTeamB() + " won by " + (10 - wkts) + " wickets"
                    : runs == target - 1 ? "Match tied"
                    : m.getTeamA() + " won by " + (target - 1 - runs) + " runs";
            m.setStatusText("RESULT: " + result);
            m.setTargetRuns(null);
        }
        m.setCurrentInnings(inn + 1);
        m.setUpcomingOver(0);
        bus.afterCommit(() -> summaries.generate(MATCH_ID, inn));     // async AI summary
    }

    /** Cricket-like probabilities: singles most common, wickets rare. */
    static Delivery randomDelivery() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int x = r.nextInt(1000);
        if (x < 40) return new Delivery(0, ExtraType.WIDE, r.nextInt(10) == 0 ? 1 : 0, false);
        if (x < 60) return new Delivery(r.nextInt(5) == 0 ? 6 : r.nextInt(3) == 0 ? 4 : 0, ExtraType.NO_BALL, 0, false);
        if (x < 75) return new Delivery(0, ExtraType.BYE, 1, false);
        if (x < 90) return new Delivery(0, ExtraType.LEG_BYE, 1, false);
        if (x < 150) return new Delivery(0, ExtraType.NONE, 0, true);
        if (x < 440) return new Delivery(0, ExtraType.NONE, 0, false);          // dot
        if (x < 710) return new Delivery(1, ExtraType.NONE, 0, false);
        if (x < 780) return new Delivery(2, ExtraType.NONE, 0, false);
        if (x < 790) return new Delivery(3, ExtraType.NONE, 0, false);
        if (x < 920) return new Delivery(4, ExtraType.NONE, 0, false);
        return new Delivery(6, ExtraType.NONE, 0, false);
    }
}
