package com.krikbuzz.ai;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SummaryGroundingTest {

    private final List<String> facts = List.of(
        "Best batting: Kohli scored 42 runs.",
        "Best bowling: Gill took 3 wickets.",
        "Turning point: over 4 produced 18 runs."
    );

    @Test
    void validRanking() {
        assertEquals(
            List.of(facts.get(2), facts.get(0), facts.get(1)),
            SummaryService.rankHighlights("F3,F1,F2", facts));
    }

    @Test
    void duplicateHighlightRejected() {
        assertNull(SummaryService.rankHighlights(
            "F1,F1,F2", facts));
    }

    @Test
    void missingHighlightRejected() {
        assertNull(SummaryService.rankHighlights(
            "F1,F2", facts));
    }

    @Test
    void fabricatedHighlightRejected() {
        assertNull(SummaryService.rankHighlights(
            "Kohli scored 999 runs,F2,F3", facts));
    }

    @Test
    void unknownHighlightRejected() {
        assertNull(SummaryService.rankHighlights(
            "F1,F2,F4", facts));
    }

    @Test
    void extraHighlightRejected() {
        assertNull(SummaryService.rankHighlights(
            "F1,F2,F3,F4", facts));
    }
}
