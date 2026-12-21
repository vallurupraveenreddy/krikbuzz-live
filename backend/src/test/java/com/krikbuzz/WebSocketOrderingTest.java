package com.krikbuzz;

import com.krikbuzz.websocket.ClientSession;
import com.krikbuzz.websocket.WebSocketHub;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WebSocketOrderingTest {

    @Test
    void outOfOrderEventsAreDeliveredInOrder() {
        List<String> received = new ArrayList<>();
        ClientSession s = new ClientSession(received::add, 100);

        s.goLive();
        s.onEvent(102, "102");
        assertTrue(received.isEmpty());

        s.onEvent(101, "101");
        assertEquals(List.of("101", "102"), received);
    }

    @Test
    void duplicatesAreIgnored() {
        List<String> received = new ArrayList<>();
        ClientSession s = new ClientSession(received::add, 100);

        s.goLive();
        s.onEvent(101, "101");
        s.onEvent(101, "101");
        assertEquals(List.of("101"), received);
    }

    @Test
    void replayRecoversMissingSequence() {
        List<String> received = new ArrayList<>();
        ClientSession s = new ClientSession(received::add, 100);

        s.setRecovery(() -> s.replay(List.of(
            new ClientSession.Pending(101, "101")
        )));

        s.goLive();
        s.onEvent(102, "102");

        assertEquals(List.of("101", "102"), received);
        assertFalse(s.hasGap());
    }

    @Test
    void failedSendDoesNotAdvanceSequence() {
        ClientSession s = new ClientSession(json -> {
            throw new IllegalStateException("Send failed");
        }, 100);

        s.goLive();

        assertThrows(IllegalStateException.class,
            () -> s.onEvent(101, "101"));

        assertEquals(100, s.getLastSent());
    }

    @Test
    void failedClientDoesNotAffectOtherClients() {
        WebSocketHub hub = new WebSocketHub(new ObjectMapper());
        List<String> received = new ArrayList<>();

        ClientSession bad = new ClientSession(json -> {
            throw new IllegalStateException("Disconnected");
        }, 0);

        ClientSession good = new ClientSession(received::add, 0);

        bad.goLive();
        good.goLive();

        hub.register("demo", bad);
        hub.register("demo", good);

        hub.dispatch("{\"type\":\"ball\",\"matchId\":\"demo\",\"seq\":1}");

        assertEquals(1, received.size());
        assertEquals(1, hub.connectionCount());
    }
}
