package com.krikbuzz.ai;

import com.krikbuzz.dto.Dtos.SummaryDto;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.InningsSummary;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.SummaryRepository;
import com.krikbuzz.websocket.EventBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import java.util.*;

/** G2: exactly three highlights per innings, computed from stored balls; the AI only polishes the wording. */
@Service
public class SummaryService {
    private static final Logger log = LoggerFactory.getLogger(SummaryService.class);
    private static final String SYSTEM =
        "Rank the three supplied cricket highlights by importance. "
        + "Return only their IDs, each exactly once, "
        + "such as F3,F1,F2. Do not generate new facts.";

    private final BallRepository balls;
    private final SummaryRepository repo;
    private final LlmClient llm;
    private final EventBus bus;

    public SummaryService(BallRepository balls, SummaryRepository repo, LlmClient llm, EventBus bus) {
        this.balls = balls; this.repo = repo; this.llm = llm; this.bus = bus;
    }

    @Async("aiExecutor")
    public void generate(String matchId, int inningsNo) {
        try {
            if (repo.findByMatchIdAndInningsNo(matchId, inningsNo).isPresent()) return;   // idempotent
            List<Ball> bs = balls.findByMatchIdAndInningsNoOrderBySeqAsc(matchId, inningsNo);
            if (bs.isEmpty()) return;
            List<String> h = facts(bs);
            String source = "FALLBACK";
            if (llm.available()) {
                try {
                    String out = llm.complete(
                        SYSTEM,
                        "F1: " + h.get(0) + "\n"
                        + "F2: " + h.get(1) + "\n"
                        + "F3: " + h.get(2), 8);

                    List<String> ranked = rankHighlights(out, h);

                    if (ranked != null) {
                        h = ranked;
                        source = "AI";
                    }

                } catch (Exception e) { log.warn("AI summary failed, using computed text: {}", e.getMessage()); }
            }
            InningsSummary s = new InningsSummary();
            s.setMatchId(matchId); s.setInningsNo(inningsNo);
            s.setHighlight1(h.get(0)); s.setHighlight2(h.get(1)); s.setHighlight3(h.get(2)); s.setSource(source);
            repo.save(s);
            bus.publish(Map.of("type", "summary", "matchId", matchId, "inningsNo", inningsNo, "highlights", h));
        } catch (Exception e) {
            log.error("Summary generation failed: {}", e.getMessage());
        }
    }

    /** Three deterministic highlights: best batter, best bowler, key turning point. */
    static List<String> facts(List<Ball> bs) {
        Map<String, int[]> bat = new LinkedHashMap<>();      // runs, balls
        Map<String, int[]> bowl = new LinkedHashMap<>();     // wickets, runs, legal balls
        TreeMap<Integer, int[]> overs = new TreeMap<>();     // runs, wickets
        for (Ball b : bs) {
            boolean batRuns = "NONE".equals(b.getExtraType()) || "NO_BALL".equals(b.getExtraType());
            if (!"WIDE".equals(b.getExtraType())) {
                int[] a = bat.computeIfAbsent(b.getStriker(), k -> new int[2]);
                if (batRuns) a[0] += b.getRunsBat();
                a[1]++;
            }
            int[] w = bowl.computeIfAbsent(b.getBowler(), k -> new int[3]);
            if (b.isWicket()) w[0]++;
            if (!"BYE".equals(b.getExtraType()) && !"LEG_BYE".equals(b.getExtraType())) w[1] += b.getDelta();
            if (b.isLegal()) w[2]++;
            int[] o = overs.computeIfAbsent(b.getOverNo(), k -> new int[2]);
            o[0] += b.getDelta(); if (b.isWicket()) o[1]++;
        }
        var topBat = bat.entrySet().stream().max(Comparator.comparingInt(e -> e.getValue()[0])).orElse(null);
        var topBowl = bowl.entrySet().stream().max(Comparator.<Map.Entry<String, int[]>>comparingInt(e -> e.getValue()[0])
                .thenComparingInt(e -> -e.getValue()[1])).orElseThrow();
        var swing = overs.entrySet().stream().filter(e -> e.getValue()[1] >= 2).findFirst();
        var big = overs.entrySet().stream().max(Comparator.comparingInt(e -> e.getValue()[0])).orElseThrow();
        String turning = swing.isPresent()
                ? "Turning point: over " + (swing.get().getKey() + 1) + " brought " + swing.get().getValue()[1] + " wickets and " + swing.get().getValue()[0] + " runs."
                : "Turning point: over " + (big.getKey() + 1) + " was the most expensive, going for " + big.getValue()[0] + " runs.";
        return List.of(
                topBat == null ? "No batter faced a non-wide delivery." : "Best batting: " + topBat.getKey() + " scored " + topBat.getValue()[0] + " off " + topBat.getValue()[1] + " balls.",
                "Best bowling: " + topBowl.getKey() + " took " + topBowl.getValue()[0] + " wicket(s) for " + topBowl.getValue()[1]
                        + " runs in " + (topBowl.getValue()[2] / 6) + "." + (topBowl.getValue()[2] % 6) + " overs.",
                turning);
    }

    static List<String> rankHighlights(
            String output, List<String> facts) {

        if (output == null || facts.size() != 3)
            return null;

        String[] ids = output.trim().split("\\s*,\\s*", -1);

        if (ids.length != 3 ||
            !new HashSet<>(Arrays.asList(ids))
                .equals(Set.of("F1", "F2", "F3")))
            return null;

        return Arrays.stream(ids)
            .map(id -> facts.get(
                Integer.parseInt(id.substring(1)) - 1))
            .toList();
    }

    public List<SummaryDto> list(String matchId) {
        return repo.findByMatchIdOrderByInningsNoDesc(matchId).stream()
                .map(s -> new SummaryDto(s.getMatchId(), s.getInningsNo(), List.of(s.getHighlight1(), s.getHighlight2(), s.getHighlight3()), s.getSource())).toList();
    }
}
