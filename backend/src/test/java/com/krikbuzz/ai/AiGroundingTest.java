package com.krikbuzz.ai;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AiGroundingTest {

    private final List<String> facts = List.of(
        "India are 42/1.",
        "Kohli scored 20 runs.",
        "The run rate is 8.4."
    );

    @Test
    void validFactSelection() {
        assertEquals(facts.get(1),
            AskService.selectFacts("F2", facts));
    }

    @Test
    void multipleFacts() {
        assertEquals(facts.get(0) + " " + facts.get(2),
            AskService.selectFacts("F1,F3", facts));
    }

    @Test
    void fabricatedScoreRejected() {
        assertNull(AskService.selectFacts(
            "India are 500/0.", facts));
    }

    @Test
    void unknownFactRejected() {
        assertNull(AskService.selectFacts("F99", facts));
    }

    @Test
    void injectedTextRejected() {
        assertNull(AskService.selectFacts(
            "F1, India scored 999 runs", facts));
    }

    @Test
    void duplicateFactsRemoved() {
        assertEquals(facts.get(0),
            AskService.selectFacts("F1,F1", facts));
    }

    @Test
    void malformedResponseRejected() {
        assertNull(AskService.selectFacts("F0", facts));
        assertNull(AskService.selectFacts("", facts));
        assertNull(AskService.selectFacts("F1,F999", facts));
    }
}
