package com.krikbuzz.util;

/** Deterministic commentary used instantly, and whenever the AI provider is down. */
public final class FallbackCommentary {
    private FallbackCommentary() { }

    public static String of(long seq, String batter, String bowler, int runsBat, String extraType,
                            int delta, boolean wicket, String dismissed, int total, int wkts) {
        int v = (int) (seq % 3);
        if (wicket) return "WICKET! " + dismissed + " is out, " + bowler + " strikes. " + total + "/" + wkts + ".";
        return switch (extraType) {
            case "WIDE" -> "Wide ball from " + bowler + ", " + delta + " run(s) added.";
            case "NO_BALL" -> "No-ball! " + delta + " run(s) and a free hit situation for the batter.";
            case "BYE" -> "Byes: " + delta + " run(s) as the keeper misses it.";
            case "LEG_BYE" -> "Leg byes: " + delta + " run(s) off the pads.";
            default -> switch (runsBat) {
                case 0 -> new String[]{"Dot ball. " + bowler + " keeps it tight.", "No run, good length from " + bowler + ".", "Defended solidly by " + batter + "."}[v];
                case 1 -> batter + " works it away for a single.";
                case 2 -> "Two runs, good running between the wickets.";
                case 3 -> "Three runs! Great effort in the outfield.";
                case 4 -> new String[]{"FOUR! " + batter + " finds the gap beautifully.", "Cracked to the boundary for four!", "Excellent timing, four runs."}[v];
                case 6 -> new String[]{"SIX! " + batter + " sends it into the stands!", "Massive hit, that's gone for six!", "Out of the park! Six runs."}[v];
                default -> runsBat + " runs.";
            };
        };
    }
}
