package com.krikbuzz.ai;

import com.krikbuzz.exception.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ModerationSafetyTest {

    @Test
    void validAllow() {
        assertFalse(ModerationService.parseVerdict("ALLOW"));
    }

    @Test
    void validBlock() {
        assertTrue(ModerationService.parseVerdict("BLOCK"));
    }

    @Test
    void malformedVerdictRejected() {
        assertThrows(IllegalArgumentException.class,
            () -> ModerationService.parseVerdict("Maybe ALLOW"));
    }

    @Test
    void emptyVerdictRejected() {
        assertThrows(IllegalArgumentException.class,
            () -> ModerationService.parseVerdict(""));
    }

    @Test
    void abusiveMessageBlockedLocally() {
        LlmClient llm = mock(LlmClient.class);
        ModerationService service = new ModerationService(llm);

        assertTrue(service.isBlocked("fuck you"));
        verifyNoInteractions(llm);
    }

    @Test
    void obfuscatedAbuseBlocked() {
        LlmClient llm = mock(LlmClient.class);
        ModerationService service = new ModerationService(llm);

        assertTrue(service.isBlocked("sh1t"));
        verifyNoInteractions(llm);
    }

    @Test
    void cleanMessageWithoutAi() {
        LlmClient llm = mock(LlmClient.class);
        ModerationService service = new ModerationService(llm);

        assertFalse(service.isBlocked("Great batting today!"));
    }

    @Test
    void providerFailurePreventsPublication() throws Exception {
        LlmClient llm = mock(LlmClient.class);

        when(llm.available()).thenReturn(true);
        when(llm.complete(anyString(), anyString(), anyInt()))
            .thenThrow(new IllegalStateException("AI HTTP 429"));

        ModerationService service = new ModerationService(llm);

        assertThrows(ApiException.class,
            () -> service.checkOrThrow("Great batting today!"));
    }

    @Test
    void invalidAiResponsePreventsPublication() throws Exception {
        LlmClient llm = mock(LlmClient.class);

        when(llm.available()).thenReturn(true);
        when(llm.complete(anyString(), anyString(), anyInt()))
            .thenReturn("Uncertain");

        ModerationService service = new ModerationService(llm);

        assertThrows(ApiException.class,
            () -> service.checkOrThrow("Great batting today!"));
    }
}
