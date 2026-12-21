package com.krikbuzz.ai;

import com.krikbuzz.dto.Dtos.BallDto;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommentaryGroundingTest {

    private BallDto ball(int runs) {
        BallDto b = mock(BallDto.class);
        when(b.striker()).thenReturn("Kohli");
        when(b.bowler()).thenReturn("Starc");
        when(b.extraType()).thenReturn("NONE");
        when(b.runs()).thenReturn(runs);
        when(b.totalRuns()).thenReturn(42);
        when(b.wickets()).thenReturn(1);
        return b;
    }

    @Test
    void dotBall() {
        String text = CommentaryService.groundedCommentary(
            ball(0), "F1");

        assertTrue(text.contains("Dot ball"));
        assertFalse(text.contains("Six runs"));
    }

    @Test
    void boundary() {
        assertTrue(CommentaryService.groundedCommentary(
            ball(4), "F2").contains("Four runs"));
    }

    @Test
    void six() {
        assertTrue(CommentaryService.groundedCommentary(
            ball(6), "F3").contains("Six runs"));
    }

    @Test
    void wicket() {
        BallDto b = ball(0);
        when(b.wicket()).thenReturn(true);
        when(b.dismissed()).thenReturn("Kohli");

        assertTrue(CommentaryService.groundedCommentary(
            b, "F1").contains("Kohli is out"));
    }

    @Test
    void wide() {
        BallDto b = ball(1);
        when(b.extraType()).thenReturn("WIDE");

        assertTrue(CommentaryService.groundedCommentary(
            b, "F2").contains("WIDE"));
    }

    @Test
    void fabricatedCommentaryRejected() {
        assertNull(CommentaryService.groundedCommentary(
            ball(0), "Kohli hits a massive six"));
    }

    @Test
    void scorePreserved() {
        assertTrue(CommentaryService.groundedCommentary(
            ball(4), "F3").contains("42/1"));
    }

    @Test
    void invalidStyleRejected() {
        assertNull(CommentaryService.groundedCommentary(
            ball(0), "F99"));
    }
}
