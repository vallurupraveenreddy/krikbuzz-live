package com.krikbuzz.controller;

import com.krikbuzz.ai.SummaryService;
import com.krikbuzz.dto.Dtos.*;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.service.BallService;
import com.krikbuzz.service.StatsService;
import com.krikbuzz.simulator.SimulatorService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/matches")
public class MatchController {
    private final StatsService stats;
    private final BallService balls;
    private final SummaryService summaries;
    private final SimulatorService simulator;

    public MatchController(StatsService stats, BallService balls, SummaryService summaries, SimulatorService simulator) {
        this.stats = stats; this.balls = balls; this.summaries = summaries; this.simulator = simulator;
    }

    @GetMapping public List<MatchSummary> list() { return stats.listMatches(); }

    @GetMapping("/{id}/balls")
    public Map<String, Object> balls(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") long since,
            @RequestParam(required = false) Integer limit) {
        return Map.of("balls", limit == null
                ? balls.allSince(id, since)
                : balls.since(id, since, Math.max(1, Math.min(1000, limit))));
    }

    @GetMapping("/{id}/state") public MatchState state(@PathVariable String id) { return stats.state(id); }
    @GetMapping("/{id}/stats") public MatchStats stats(@PathVariable String id) { return stats.stats(id); }
    @GetMapping("/{id}/summaries") public List<SummaryDto> summaries(@PathVariable String id) { return summaries.list(id); }

    /** ADMIN only (enforced in SecurityConfig, so a FAN gets 403). Generates 1..50 deliveries now. */
    @PostMapping("/{id}/simulate")
    public Map<String, Object> simulate(@PathVariable String id, @RequestBody(required = false) SimulateRequest req) {
        if (!SimulatorService.MATCH_ID.equals(id)) throw new ApiException(HttpStatus.NOT_FOUND, "Only the demo match can be simulated");
        int n = req == null || req.balls() == null ? 1 : Math.max(1, Math.min(50, req.balls()));
        List<BallDto> out = new ArrayList<>();
        for (int i = 0; i < n; i++) { BallDto b = simulator.step(); if (b != null) out.add(b); }
        return Map.of("generated", out.size(), "balls", out);
    }
}
