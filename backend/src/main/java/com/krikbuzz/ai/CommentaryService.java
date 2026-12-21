package com.krikbuzz.ai;

import com.krikbuzz.dto.Dtos.BallDto;
import com.krikbuzz.repository.CommentaryRepository;
import com.krikbuzz.websocket.EventBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

/**
 * Runs on the aiExecutor thread pool, AFTER the ball was already broadcast with fallback commentary.
 * If the AI is slow or down, nothing is delayed: the fallback text simply stays.
 */
@Service
public class CommentaryService {
    private static final Logger log = LoggerFactory.getLogger(CommentaryService.class);

    private static final String SYSTEM =
        "Return exactly one of the supplied cricket commentary sentences. No extra text.";

    private final LlmClient llm;
    private final CommentaryRepository repo;
    private final EventBus bus;

    public CommentaryService(LlmClient llm, CommentaryRepository repo, EventBus bus) {
        this.llm = llm; this.repo = repo; this.bus = bus;
    }

    @Async("aiExecutor")
    public void enhance(BallDto b, Long ballId) {
        if (!llm.available()) return;

        List<String> candidates = commentaryCandidates(b);

        for (int attempt = 1; attempt <= 1; attempt++) {              // one safe retry
            try {
                String selected = llm.complete(
                    SYSTEM, String.join("\n", candidates), 4, true).trim();

                String line = validateAiLine(selected, candidates);

                if (line == null || line.length() > 200
                    || line.split("\\s+").length > 20) return;

                final String text = line;
                repo.findByBallId(ballId).ifPresent(c -> { c.setText(text); c.setSource("AI"); repo.save(c); });
                Map<String, Object> ev = new LinkedHashMap<>();
                ev.put("type", "commentary"); ev.put("matchId", b.matchId()); ev.put("seq", b.seq()); ev.put("commentary", text);
                bus.publish(ev);
                return;
            } catch (Exception e) {
                log.debug("AI commentary attempt {} failed for seq {}: {}", attempt, b.seq(), e.getMessage());
            }
        }
    }


    static List<String> commentaryCandidates(BallDto b) {
        String batter = b.striker();
        String bowler = b.bowler();
        int runs = b.runs();
        String runText = runs + (runs == 1 ? " run" : " runs");

        if (b.wicket()) {
            return List.of(
                b.dismissed() + " is out.",
                "Wicket: " + b.dismissed() + ".");
        }

        if (!"NONE".equals(b.extraType())) {
            String extra = switch (b.extraType()) {
                case "WIDE" -> "Wide";
                case "NO_BALL" -> "No ball";
                case "BYE" -> "Bye";
                case "LEG_BYE" -> "Leg bye";
                default -> "Extra";
            };

            return List.of(
                extra + ": " + runText + ".",
                extra + ", " + runText + " in total.");
        }

        return switch (runs) {
            case 0 -> List.of(
                batter + " faces a dot ball.",
                bowler + " bowls a dot ball.");
            case 1 -> List.of(
                batter + " takes a single.",
                "One run for " + batter + ".");
            case 4 -> List.of(
                batter + " hits four.",
                "Four runs for " + batter + ".");
            case 6 -> List.of(
                batter + " hits six.",
                "Six runs for " + batter + ".");
            default -> List.of(
                batter + " adds " + runText + ".",
                runText + " for " + batter + ".");
        };
    }

    static String validateAiLine(String output, List<String> candidates) {
        if (output == null) return null;
        String line = output.trim();
        return candidates.contains(line) ? line : null;
    }

    static String groundedCommentary(BallDto b, String style) {
        String event;

        if (b.wicket()) {
            event = b.dismissed() + " is out";
        } else if (!"NONE".equals(b.extraType())) {
            event = b.extraType().replace('_', ' ')
                + ", " + b.runs() + " total run(s)";
        } else {
            event = switch (b.runs()) {
                case 0 -> "Dot ball";
                case 4 -> "Four runs";
                case 6 -> "Six runs";
                default -> b.runs() + " run(s)";
            };
        }

        String score = b.totalRuns() + "/" + b.wickets();

        return switch (style) {
            case "F1" -> b.striker() + ": " + event
                + ". Score " + score + ".";
            case "F2" -> b.bowler() + " to " + b.striker()
                + ": " + event + ".";
            case "F3" -> "Score " + score + ". " + event
                + " at " + b.over() + "." + b.ball() + ".";
            default -> null;
        };
    }
}
