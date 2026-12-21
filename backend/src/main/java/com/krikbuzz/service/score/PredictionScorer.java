package com.krikbuzz.service.score;

import java.util.List;

/** Buckets: 0-5, 6-10, 11+. Exact = 10 pts, adjacent = 3 pts, else 0. */
public final class PredictionScorer {
    public static final List<String> BUCKETS = List.of("0-5", "6-10", "11+");
    private PredictionScorer() { }

    public static String bucketOf(int runs) {
        if (runs <= 5) return "0-5";
        if (runs <= 10) return "6-10";
        return "11+";
    }

    public static int points(String predictedBucket, int actualRuns) {
        int diff = Math.abs(BUCKETS.indexOf(predictedBucket) - BUCKETS.indexOf(bucketOf(actualRuns)));
        return diff == 0 ? 10 : diff == 1 ? 3 : 0;
    }
}
