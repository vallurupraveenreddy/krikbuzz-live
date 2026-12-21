package com.krikbuzz.service;

import com.krikbuzz.dto.Dtos.*;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.CricketMatch;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.util.Teams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/**
 * The single source of truth for every number shown to users or given to the AI.
 * Everything is computed from the stored balls, nothing is hardcoded.
 */
@Service
@Transactional(readOnly = true)
public class StatsService {
    private final MatchRepository matches;
    private final BallRepository balls;
    private final int maxOvers;

    public StatsService(MatchRepository matches, BallRepository balls, @Value("${app.simulator.overs}") int maxOvers) {
        this.matches = matches; this.balls = balls; this.maxOvers = maxOvers;
    }

    private CricketMatch match(String id) {
        return matches.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
    }

    static String overs(int legal) { return (legal / 6) + "." + (legal % 6); }
    private static boolean faced(Ball b) { return b.isLegal() || "NO_BALL".equals(b.getExtraType()); }
    private static boolean batRuns(Ball b) { return "NONE".equals(b.getExtraType()) || "NO_BALL".equals(b.getExtraType()); }
    private static String token(Ball b) {
        if (b.isWicket()) return "W";
        return switch (b.getExtraType()) {
            case "WIDE" -> b.getDelta() > 1 ? "Wd" + (b.getDelta() - 1) : "Wd";
            case "NO_BALL" -> "Nb" + (b.getDelta() > 1 ? b.getDelta() - 1 : "");
            case "BYE" -> b.getDelta() + "b";
            case "LEG_BYE" -> b.getDelta() + "lb";
            default -> String.valueOf(b.getDelta());
        };
    }

    public List<MatchSummary> listMatches() {
        return matches.findAll().stream().map(m -> new MatchSummary(m.getId(), m.getTeamA(), m.getTeamAShort(),
                m.getTeamB(), m.getTeamBShort(), m.getStatus(), clean(m.getStatusText()), m.getCurrentInnings(), m.getLastSeq())).toList();
    }

    private static String clean(String s) { return s != null && s.startsWith("RESULT: ") ? s.substring(8) : s; }

    public MatchState state(String matchId) {
        CricketMatch m = match(matchId);
        int inn = m.getCurrentInnings();
        List<Ball> bs = balls.findByMatchIdAndInningsNoOrderBySeqAsc(matchId, inn);
        List<String> order = Teams.batting(inn);
        int legal = (int) bs.stream().filter(Ball::isLegal).count();
        int runs = bs.isEmpty() ? 0 : bs.get(bs.size() - 1).getTotalRuns();
        int wkts = bs.isEmpty() ? 0 : bs.get(bs.size() - 1).getTotalWickets();
        boolean chase = inn % 2 == 0 && m.getTargetRuns() != null;
        Integer target = chase ? m.getTargetRuns() : null;
        Integer remRuns = chase ? Math.max(0, target - runs) : null;
        Integer remBalls = chase ? maxOvers * 6 - legal : null;
        Double rrr = chase && remBalls > 0 ? round(remRuns * 6.0 / remBalls) : null;

        String striker = bs.isEmpty() ? order.get(0) : bs.get(bs.size() - 1).getCurStriker();
        String non = bs.isEmpty() ? order.get(1) : bs.get(bs.size() - 1).getCurNonStriker();
        Map<String, int[]> bat = batterMap(bs);
        String bowler = bs.isEmpty() ? Teams.bowler(inn, 0) : bs.get(bs.size() - 1).getBowler();

        List<String> lastSix = new ArrayList<>();
        for (int i = Math.max(0, bs.size() - 6); i < bs.size(); i++) lastSix.add(token(bs.get(i)));

        int lastWicketIdx = -1;
        for (int i = 0; i < bs.size(); i++) if (bs.get(i).isWicket()) lastWicketIdx = i;
        int pRuns = 0, pBalls = 0;
        for (int i = lastWicketIdx + 1; i < bs.size(); i++) { pRuns += bs.get(i).getDelta(); if (bs.get(i).isLegal()) pBalls++; }

        List<String> recent = new ArrayList<>();
        for (int i = bs.size() - 1; i >= 0 && recent.size() < 3; i--) {
            Ball b = bs.get(i);
            if (b.isWicket()) recent.add(b.getDismissed() + " (" + b.getOverNo() + "." + b.getBallNo() + ") " + b.getTotalRuns() + "/" + b.getTotalWickets());
        }
        boolean aBats = Teams.teamABats(inn);
        int upcoming = m.getUpcomingOver();
        return new MatchState(matchId, m.getTeamA(), m.getTeamAShort(), m.getTeamB(), m.getTeamBShort(),
                inn, (inn - 1) % 2 + 1, (inn - 1) / 2 + 1,
                aBats ? m.getTeamA() : m.getTeamB(), aBats ? m.getTeamAShort() : m.getTeamBShort(),
                runs, wkts, overs(legal), maxOvers, legal == 0 ? 0 : round(runs * 6.0 / legal),
                target, rrr, remRuns, remBalls,
                striker, bat.getOrDefault(striker, new int[3])[0], bat.getOrDefault(striker, new int[3])[1],
                non, bat.getOrDefault(non, new int[3])[0], bat.getOrDefault(non, new int[3])[1],
                bowler, lastSix, pRuns, pBalls, recent, m.getStatus(), clean(m.getStatusText()),
                upcoming, upcoming < maxOvers, m.getLastSeq());
    }

    /** name -> {runs, balls faced, fours, sixes} */
    private Map<String, int[]> batterMap(List<Ball> bs) {
        Map<String, int[]> map = new LinkedHashMap<>();
        for (Ball b : bs) {
            if (faced(b) && !"WIDE".equals(b.getExtraType())) {
                int[] a = map.computeIfAbsent(b.getStriker(), k -> new int[4]);
                if (batRuns(b)) { a[0] += b.getRunsBat(); if (b.getRunsBat() == 4) a[2]++; if (b.getRunsBat() == 6) a[3]++; }
                a[1]++;
            }
        }
        return map;
    }

    public MatchStats stats(String matchId) {
        CricketMatch m = match(matchId);
        List<Ball> bs = balls.findByMatchIdAndInningsNoOrderBySeqAsc(matchId, m.getCurrentInnings());
        TreeMap<Integer, int[]> perOver = new TreeMap<>();
        Map<String, int[]> bowl = new LinkedHashMap<>();
        int boundaries = 0, extras = 0;
        for (Ball b : bs) {
            int[] o = perOver.computeIfAbsent(b.getOverNo(), k -> new int[2]);
            o[0] += b.getDelta(); if (b.isWicket()) o[1]++;
            int[] w = bowl.computeIfAbsent(b.getBowler(), k -> new int[3]);
            if (b.isLegal()) w[0]++;
            if (!"BYE".equals(b.getExtraType()) && !"LEG_BYE".equals(b.getExtraType())) w[1] += b.getDelta();
            if (b.isWicket()) w[2]++;
            if (batRuns(b) && (b.getRunsBat() == 4 || b.getRunsBat() == 6)) boundaries++;
            if (!"NONE".equals(b.getExtraType())) extras += b.getDelta() - ("NO_BALL".equals(b.getExtraType()) ? b.getRunsBat() : 0);
        }
        List<OverStat> overs = perOver.entrySet().stream().map(e -> new OverStat(e.getKey() + 1, e.getValue()[0], e.getValue()[1])).toList();
        List<BatterStat> batters = batterMap(bs).entrySet().stream()
                .map(e -> new BatterStat(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2], e.getValue()[3]))
                .sorted((a, b) -> b.runs() - a.runs()).toList();
        List<BowlerStat> bowlers = bowl.entrySet().stream()
                .map(e -> new BowlerStat(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2])).toList();
        return new MatchStats(overs, batters, bowlers, boundaries, extras);
    }

    /** Plain-English facts (key -> sentence). This is the ONLY data the AI is allowed to see. */
    public Map<String, String> facts(String matchId) {
        MatchState s = state(matchId);
        MatchStats st = stats(matchId);
        Map<String, String> f = new LinkedHashMap<>();
        f.put("score", s.battingTeam() + " are " + s.runs() + "/" + s.wickets() + " after " + s.overs() + " overs (innings " + s.innings() + ").");
        f.put("wickets", s.wickets() + " wickets have fallen in this innings." + (s.recentWickets().isEmpty() ? "" : " Most recent: " + s.recentWickets().get(0) + "."));
        f.put("runrate", "The current run rate is " + s.runRate() + " runs per over."
                + (s.requiredRate() != null ? " The required rate is " + s.requiredRate() + "." : ""));
        if (s.target() != null) f.put("target", "The target is " + s.target() + ". " + s.remainingRuns() + " runs needed from " + s.remainingBalls() + " balls.");
        if (!st.batters().isEmpty()) {
            BatterStat t = st.batters().get(0);
            f.put("topscorer", "The top scorer this innings is " + t.name() + " with " + t.runs() + " runs off " + t.balls() + " balls.");
        }
        f.put("batting", "At the crease: " + s.striker() + " (" + s.strikerRuns() + " off " + s.strikerBalls() + ", on strike) and "
                + s.nonStriker() + " (" + s.nonStrikerRuns() + " off " + s.nonStrikerBalls() + ").");
        f.put("bowler", "The current bowler is " + s.bowler() + ".");
        f.put("boundaries", st.boundaries() + " boundaries (fours and sixes) have been hit this innings.");
        f.put("fours", st.batters().stream()
                .mapToInt(BatterStat::fours).sum()
                + " fours have been hit this innings.");

        f.put("sixes", st.batters().stream()
                .mapToInt(BatterStat::sixes).sum()
                + " sixes have been hit this innings.");

        f.put("partnership", "The current partnership is " + s.partnershipRuns() + " runs off " + s.partnershipBalls() + " balls.");
        List<Ball> bs = balls.findByMatchIdAndInningsNoOrderBySeqAsc(matchId, s.inningsNo());
        Integer lastOver = null;
        for (Ball b : bs) if (b.isLegal() && b.getBallNo() == 6) lastOver = b.getOverNo();
        if (lastOver != null) {
            final int lo = lastOver;
            int r = bs.stream().filter(b -> b.getOverNo() == lo).mapToInt(Ball::getDelta).sum();
            f.put("lastover", "The last completed over (over " + (lo + 1) + ") produced " + r + " runs.");
        } else f.put("lastover", "No over has been completed yet in this innings.");
        return f;
    }

    private static double round(double v) { return Math.round(v * 100.0) / 100.0; }
}
