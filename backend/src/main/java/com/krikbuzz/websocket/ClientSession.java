package com.krikbuzz.websocket;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

public class ClientSession {

    public interface Sender {
        void send(String json);
    }

    public record Pending(long seq, String json) {}

    private final Sender sender;
    private static final int MAX_BUFFER = 10000;
    private Runnable recovery = () -> {};
    private final TreeMap<Long, String> buffer = new TreeMap<>();
    private final List<String> otherEvents = new ArrayList<>();

    private boolean live = false;
    private long lastSent;

    public ClientSession(Sender sender, long since) {
        this.sender = sender;
        this.lastSent = since;
    }

    public synchronized void onEvent(long seq, String json) {
        if (seq < 0) {
            if (live) sender.send(json);
            else {
                if (otherEvents.size() >= MAX_BUFFER) {
                    throw new IllegalStateException("Event buffer limit exceeded");
                }
                otherEvents.add(json);
            }
            return;
        }

        if (seq <= lastSent) return;

        buffer.putIfAbsent(seq, json);

        if (buffer.size() > MAX_BUFFER) {
            throw new IllegalStateException("Ball buffer limit exceeded");
        }

        if (live) {
            drain();
            if (hasGap()) recovery.run();
        }
    }

    public synchronized void replay(List<Pending> missed) {
        for (Pending p : missed) {
            if (p.seq() > lastSent) {
                buffer.putIfAbsent(p.seq(), p.json());
            }
        }
        drain();
    }

    public synchronized void goLive() {
        drain();

        for (String json : otherEvents) {
            sender.send(json);
        }

        otherEvents.clear();
        live = true;
        if (hasGap()) recovery.run();
    }

    public synchronized void setRecovery(Runnable recovery) {
        this.recovery = recovery;
    }

    private void drain() {
        while (buffer.containsKey(lastSent + 1)) {
            long next = lastSent + 1;

            sender.send(buffer.get(next));

            buffer.remove(next);
            lastSent = next;
        }
    }

    public synchronized long getLastSent() {
        return lastSent;
    }

    public synchronized boolean isLive() {
        return live;
    }

    public synchronized boolean hasGap() {
        return !buffer.isEmpty()
                && buffer.firstKey() > lastSent + 1;
    }
}
