package com.krikbuzz.service.score;

import java.util.List;

/**
 * Score calculation rules in ONE place. No database, no Spring, so it is easy to test.
 * Rules:
 *  - Wide: 1 run + any runs run; NOT a legal ball.
 *  - No-ball: 1 run + bat runs; NOT a legal ball.
 *  - Bye / leg bye: legal ball, runs go to extras.
 *  - 6 legal balls end an over: over++ and strike swaps.
 *  - Odd number of runs run => batters swap ends.
 *  - Wicket: striker is out, next batter comes in as striker.
 */
public class InningsState {
    private final List<String> battingOrder;
    private final int maxOvers;
    private int over, legalInOver, legalBalls, runs, wickets, nextBatter = 2;
    private String striker, nonStriker;

    public InningsState(List<String> battingOrder, int maxOvers) {
        this.battingOrder = battingOrder;
        this.maxOvers = maxOvers;
        this.striker = battingOrder.get(0);
        this.nonStriker = battingOrder.get(1);
    }

    public Outcome apply(Delivery d) {
        int overNo = over;
        String s = striker, ns = nonStriker;
        boolean legal;
        int delta, ran;
        switch (d.extraType()) {
            case WIDE -> { legal = false; delta = 1 + d.extraRuns(); ran = d.extraRuns(); }
            case NO_BALL -> { legal = false; delta = 1 + d.runsBat() + d.extraRuns(); ran = d.runsBat() + d.extraRuns(); }
            case BYE, LEG_BYE -> { legal = true; delta = d.extraRuns(); ran = d.extraRuns(); }
            default -> { legal = true; delta = d.runsBat(); ran = d.runsBat(); }
        }
        // A wicket can only fall on a legal ball (keeps the rules simple)
        boolean wicket = d.wicket() && legal && ran == 0;
        String dismissed = null;
        runs += delta;
        if (legal) { legalInOver++; legalBalls++; }
        if (wicket) {
            wickets++;
            dismissed = striker;
            striker = wickets < 10 && nextBatter < battingOrder.size() ? battingOrder.get(nextBatter++) : striker;
        }
        if (ran % 2 == 1) swap();
        int ballNo = legalInOver;
        boolean overCompleted = false;
        if (legalInOver == 6) { over++; legalInOver = 0; swap(); overCompleted = true; }
        return new Outcome(legal, delta, overNo, ballNo, s, ns, striker, nonStriker,
                overCompleted, wicket, dismissed, runs, wickets);
    }

    private void swap() { String t = striker; striker = nonStriker; nonStriker = t; }

    /** Innings ends: all out, overs finished, or chase target reached. */
    public boolean isOver(Integer target) {
        return wickets >= 10 || over >= maxOvers || (target != null && runs >= target);
    }

    public int getRuns() { return runs; }
    public int getWickets() { return wickets; }
    public int getOver() { return over; }
    public int getLegalInOver() { return legalInOver; }
    public int getLegalBalls() { return legalBalls; }
    public String getStriker() { return striker; }
    public String getNonStriker() { return nonStriker; }
}
