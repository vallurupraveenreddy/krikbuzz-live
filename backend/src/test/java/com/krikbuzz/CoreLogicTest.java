package com.krikbuzz;

import com.krikbuzz.service.score.*;
import com.krikbuzz.service.score.Delivery.ExtraType;
import com.krikbuzz.websocket.ClientSession;
import com.krikbuzz.websocket.ClientSession.Pending;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CoreLogicTest {
    private static final List<String> ORDER = List.of("A","B","C","D","E","F","G","H","I","J","K");
    private InningsState fresh() { return new InningsState(ORDER, 5); }
    private Delivery bat(int r) { return new Delivery(r, ExtraType.NONE, 0, false); }

    @Test void wideIsNotALegalBall() {
        InningsState s = fresh();
        Outcome o = s.apply(new Delivery(0, ExtraType.WIDE, 0, false));
        assertFalse(o.legal()); assertEquals(1, o.delta()); assertEquals(0, s.getLegalInOver());
    }
    @Test void noBallAddsOnePlusBatRunsAndIsNotLegal() {
        InningsState s = fresh();
        Outcome o = s.apply(new Delivery(4, ExtraType.NO_BALL, 0, false));
        assertFalse(o.legal()); assertEquals(5, o.delta()); assertEquals(0, s.getLegalBalls());
    }
    @Test void byesAndLegByesAreLegalExtras() {
        InningsState s = fresh();
        assertTrue(s.apply(new Delivery(0, ExtraType.BYE, 2, false)).legal());
        assertEquals(2, s.getRuns()); assertEquals(1, s.getLegalInOver());
    }
    @Test void overCompletesAfterSixLegalBallsOnly() {
        InningsState s = fresh();
        s.apply(new Delivery(0, ExtraType.WIDE, 0, false));
        for (int i = 0; i < 5; i++) s.apply(bat(0));
        assertEquals(0, s.getOver());
        Outcome last = s.apply(bat(0));
        assertTrue(last.overCompleted()); assertEquals(1, s.getOver()); assertEquals(0, s.getLegalInOver());
    }
    @Test void strikeRotatesOnOddRunsAndAtOverEnd() {
        InningsState s = fresh();
        s.apply(bat(1)); assertEquals("B", s.getStriker());
        s.apply(bat(2)); assertEquals("B", s.getStriker());
        s.apply(bat(0)); s.apply(bat(0)); s.apply(bat(0)); s.apply(bat(0));
        assertEquals("A", s.getStriker());   // over ended -> swapped
    }
    @Test void wicketBringsNextBatterAndCountsWickets() {
        InningsState s = fresh();
        Outcome o = s.apply(new Delivery(0, ExtraType.NONE, 0, true));
        assertTrue(o.wicket()); assertEquals("A", o.dismissed()); assertEquals(1, s.getWickets());
        assertEquals("C", s.getStriker());
    }
    @Test void wicketIgnoredOnWide() {
        InningsState s = fresh();
        assertFalse(s.apply(new Delivery(0, ExtraType.WIDE, 0, true)).wicket());
    }
    @Test void inningsEndsAllOutOversOrTarget() {
        InningsState s = fresh();
        for (int i = 0; i < 10; i++) s.apply(new Delivery(0, ExtraType.NONE, 0, true));
        assertTrue(s.isOver(null));
        InningsState t = fresh(); t.apply(bat(6));
        assertTrue(t.isOver(6)); assertFalse(t.isOver(7));
    }
    @Test void predictionBucketsAndPoints() {
        assertEquals("0-5", PredictionScorer.bucketOf(5));
        assertEquals("6-10", PredictionScorer.bucketOf(6));
        assertEquals("11+", PredictionScorer.bucketOf(11));
        assertEquals(10, PredictionScorer.points("6-10", 8));
        assertEquals(3, PredictionScorer.points("0-5", 8));
        assertEquals(3, PredictionScorer.points("11+", 8));
        assertEquals(0, PredictionScorer.points("0-5", 14));
    }
    @Test void replayThenBufferedLiveIsOrderedWithoutDuplicatesOrGaps() {
        List<String> got = new ArrayList<>();
        ClientSession c = new ClientSession(got::add, 2);
        c.onEvent(6, "b6");                 // live events arrive WHILE replaying
        c.onEvent(5, "b5");                 // (already in DB too: duplicate of replay)
        c.replay(List.of(new Pending(3, "b3"), new Pending(4, "b4"), new Pending(5, "b5")));
        c.goLive();
        c.onEvent(7, "b7");
        c.onEvent(7, "b7");                 // duplicate live delivery ignored
        assertEquals(List.of("b3","b4","b5","b6","b7"), got);
        assertEquals(7, c.getLastSent());
    }
}
