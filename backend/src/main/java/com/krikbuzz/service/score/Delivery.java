package com.krikbuzz.service.score;

/** One delivery as decided by the simulator (or an admin). Pure data, no framework. */
public record Delivery(int runsBat, ExtraType extraType, int extraRuns, boolean wicket) {
    public enum ExtraType { NONE, WIDE, NO_BALL, BYE, LEG_BYE }
}
