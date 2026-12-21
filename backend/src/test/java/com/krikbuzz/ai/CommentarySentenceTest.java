package com.krikbuzz.ai;

import com.krikbuzz.dto.Dtos.BallDto;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommentarySentenceTest {

    @Test
    void validSentenceAccepted() {
        var lines = List.of("Four runs for V. Rao.");
        assertEquals(lines.get(0),
            CommentaryService.validateAiLine(lines.get(0), lines));
    }

    @Test
    void inventedRunsRejected() {
        assertNull(CommentaryService.validateAiLine(
            "Six runs for V. Rao.",
            List.of("Four runs for V. Rao.")));
    }

    @Test
    void actualWicketOnly() {
        BallDto b = mock(BallDto.class);
        when(b.wicket()).thenReturn(true);
        when(b.dismissed()).thenReturn("V. Rao");

        var lines = CommentaryService.commentaryCandidates(b);

        assertTrue(lines.contains("V. Rao is out."));
        assertNull(CommentaryService.validateAiLine(
            "K. Nair is out.", lines));
    }

    @Test
    void extrasNotCreditedToBatter() {
        BallDto b = mock(BallDto.class);
        when(b.extraType()).thenReturn("LEG_BYE");
        when(b.runs()).thenReturn(1);

        assertEquals("Leg bye: 1 run.",
            CommentaryService.commentaryCandidates(b).get(0));
    }

    @Test
    void fourRunsAreCorrect() {
        BallDto b = mock(BallDto.class);
        when(b.extraType()).thenReturn("NONE");
        when(b.striker()).thenReturn("V. Rao");
        when(b.runs()).thenReturn(4);

        assertTrue(CommentaryService.commentaryCandidates(b)
            .contains("Four runs for V. Rao."));
    }
}
