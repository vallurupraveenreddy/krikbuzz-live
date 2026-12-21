package com.krikbuzz.service;

import com.krikbuzz.ai.ModerationService;
import com.krikbuzz.dto.Dtos.ChatDto;
import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.*;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.util.RedisSupport;
import com.krikbuzz.websocket.EventBus;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class ChatService {
    private final ChatRepository chats;
    private final UserRepository users;
    private final MatchRepository matches;
    private final RedisSupport limiter;
    private final ModerationService moderation;
    private final EventBus bus;

    public ChatService(ChatRepository chats, UserRepository users, MatchRepository matches, RedisSupport limiter,
                       ModerationService moderation, EventBus bus) {
        this.chats = chats; this.users = users; this.matches = matches; this.limiter = limiter;
        this.moderation = moderation; this.bus = bus;
    }

    /** Order: validate -> rate limit (5 per 10s per user) -> moderate (422) -> save -> broadcast. */
    public ChatDto send(AuthUser auth, String matchId, String raw) {
        if (!matches.existsById(matchId)) throw new ApiException(HttpStatus.NOT_FOUND, "Match not found");
        String text = sanitize(raw);
        if (text.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Message cannot be empty");
        if (text.length() > 300) throw new ApiException(HttpStatus.BAD_REQUEST, "Message too long (max 300 characters)");
        if (!limiter.allowSlidingWindow("rl:chat:sliding:" + auth.id(), 5, 10_000))
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Slow down: max 5 messages per 10 seconds");
        moderation.checkOrThrow(text);

        ChatMessage m = new ChatMessage();
        m.setMatchId(matchId); m.setUser(users.getReferenceById(auth.id())); m.setContent(text);
        chats.saveAndFlush(m);
        ChatDto dto = new ChatDto(m.getId(), auth.id(), auth.name(), text, m.getCreatedAt().toString());
        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("type", "chat"); ev.put("matchId", matchId); ev.put("id", dto.id()); ev.put("userId", dto.userId());
        ev.put("user", dto.user()); ev.put("message", text); ev.put("createdAt", dto.createdAt());
        bus.publish(ev);
        return dto;
    }

    public List<ChatDto> history(String matchId) {
        List<ChatDto> list = new ArrayList<>();
        for (ChatMessage m : chats.findByMatchIdOrderByIdDesc(matchId, PageRequest.of(0, 50)))
            list.add(new ChatDto(m.getId(), m.getUser().getId(), m.getUser().getName(), m.getContent(), m.getCreatedAt().toString()));
        Collections.reverse(list);        // oldest first
        return list;
    }

    /** Remove HTML tags and control characters. The frontend also renders text safely (no innerHTML). */
    static String sanitize(String s) {
        if (s == null) return "";
        return s.replaceAll("<[^>]*>", "").replaceAll("[\\p{Cntrl}&&[^\n]]", "").replaceAll("\\s+", " ").trim();
    }
}
