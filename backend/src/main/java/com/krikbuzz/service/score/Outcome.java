package com.krikbuzz.service.score;

/** Everything that changed because of one delivery. */
public record Outcome(boolean legal, int delta, int overNo, int ballNo,
                      String striker, String nonStriker,
                      String curStriker, String curNonStriker,
                      boolean overCompleted, boolean wicket, String dismissed,
                      int totalRuns, int totalWickets) { }
