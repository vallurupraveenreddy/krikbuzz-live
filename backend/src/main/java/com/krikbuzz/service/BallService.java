package com.krikbuzz.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.ai.CommentaryService;
import com.krikbuzz.dto.Dtos.BallDto;
import com.krikbuzz.entity.*;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.*;
import com.krikbuzz.util.FallbackCommentary;
import com.krikbuzz.websocket.ClientSession;
import com.krikbuzz.websocket.EventBus;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BallService {
    private final MatchRepository matches;
    private final BallRepository balls;
    private final CommentaryRepository commentaries;
    private final EventBus bus;
    private final CommentaryService commentaryService;
    private final ObjectMapper mapper;
    private final WicketPushService wicketPush;

    public BallService(MatchRepository matches, BallRepository balls, CommentaryRepository commentaries,
                       EventBus bus, CommentaryService commentaryService, ObjectMapper mapper, WicketPushService wicketPush) {
        this.matches = matches; this.balls = balls; this.commentaries = commentaries;
        this.bus = bus; this.commentaryService = commentaryService; this.mapper = mapper; this.wicketPush = wicketPush;
    }

    /**
     * Store a ball, give it the next sequence number, and broadcast AFTER commit.
     * The match row is locked (SELECT ... FOR UPDATE) so two writers can never take the same seq.
     * UNIQUE(match_id, seq) in MySQL is the last safety net.
     */
    @Transactional
    public BallDto record(Ball b) {
        CricketMatch m = matches.lockById(b.getMatchId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        long seq = m.getLastSeq() + 1;
        b.setSeq(seq);
        m.setLastSeq(seq);
        m.setUpcomingOver(b.getOverNo() + 1);          // the over containing this ball has started => locked
        balls.save(b);

        String text = FallbackCommentary.of(seq, b.getStriker(), b.getBowler(), b.getRunsBat(), b.getExtraType(),
                b.getDelta(), b.isWicket(), b.getDismissed(), b.getTotalRuns(), b.getTotalWickets());
        Commentary c = new Commentary();
        c.setBallId(b.getId()); c.setText(text); c.setSource("FALLBACK");
        commentaries.save(c);

        BallDto dto = toDto(b, text);
        bus.afterCommit(() -> {
            bus.publish(dto);                          // 1. broadcast immediately with fallback text
            wicketPush.notifyWicket(dto);
            commentaryService.enhance(dto, b.getId()); // 2. AI commentary later, asynchronously
        });
        return dto;
    }

    @Transactional(readOnly = true)
    public List<BallDto> since(String matchId, long since, int limit) {
        List<Ball> list = balls.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since, PageRequest.of(0, limit));
        Map<Long, String> text = commentaries.findByBallIdIn(list.stream().map(Ball::getId).toList()).stream()
                .collect(Collectors.toMap(Commentary::getBallId, Commentary::getText));
        return list.stream().map(b -> toDto(b, text.getOrDefault(b.getId(), ""))).toList();
    }

    /** Used by the WebSocket replay: all missed balls, in order, as ready-to-send JSON. */
    public List<ClientSession.Pending> missedSince(String matchId, long since) {
        List<ClientSession.Pending> out = new ArrayList<>();
        long cursor = since;
        while (true) {
            List<BallDto> page = since(matchId, cursor, 500);
            for (BallDto d : page) {
                try { out.add(new ClientSession.Pending(d.seq(), mapper.writeValueAsString(d))); }
                catch (Exception e) { throw new IllegalStateException(e); }
                cursor = d.seq();
            }
            if (page.size() < 500) return out;
        }
    }


    @Transactional(readOnly = true)
    public List<BallDto> allSince(String matchId, long since) {
        long end = matches.findById(matchId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Match not found"))
                .getLastSeq();

        List<BallDto> result = new ArrayList<>();
        long cursor = since;

        while (cursor < end) {
            List<BallDto> page = since(matchId, cursor, 500);
            if (page.isEmpty()) break;

            for (BallDto ball : page) {
                if (ball.seq() > end) return result;
                result.add(ball);
                cursor = ball.seq();
            }
        }
        return result;
    }

    public static BallDto toDto(Ball b, String commentary) {
        return new BallDto("ball", b.getSeq(), b.getMatchId(), b.getInningsNo(), b.getOverNo(), b.getBallNo(),
                b.getDelta(), b.getTotalRuns(), b.getTotalWickets(), b.isLegal(), b.getExtraType(), b.getRunsBat(),
                b.getStriker(), b.getBowler(), b.isWicket(), b.getDismissed(), commentary, b.getCreatedAt().toString());
    }
}
