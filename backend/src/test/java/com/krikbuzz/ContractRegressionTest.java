package com.krikbuzz;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.dto.Dtos.*;
import com.krikbuzz.entity.CricketMatch;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.service.BallService;
import org.junit.jupiter.api.Test;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ContractRegressionTest {

    @Test
    void acceptsRequiredPredictionFields() throws Exception {
        var request = new ObjectMapper().readValue(
            """
            {"innings":2,"over":3,"bucket":"6-10"}
            """, PredictionRequest.class);

        assertEquals(2, request.inningsNo());
        assertEquals(3, request.overNo());
        assertEquals("6-10", request.bucket());
    }

    @Test
    void acceptsExistingFrontendFields() throws Exception {
        var request = new ObjectMapper().readValue(
            """
            {"inningsNo":2,"overNo":3,"bucket":"11+"}
            """, PredictionRequest.class);

        assertEquals(2, request.inningsNo());
        assertEquals(3, request.overNo());
        assertEquals("11+", request.bucket());
    }

    @Test
    void historyReturnsMoreThan1000BallsInOrder() {
        var repository = mock(MatchRepository.class);
        var match = mock(CricketMatch.class);

        when(repository.findById("demo"))
            .thenReturn(Optional.of(match));

        when(match.getLastSeq()).thenReturn(1203L);

        var service = spy(new BallService(
            repository, null, null, null, null, null, null));

        doAnswer(inv -> {
            long cursor = inv.getArgument(1);
            int limit = inv.getArgument(2);
            List<BallDto> page = new ArrayList<>();

            for (long i = cursor + 1;
                 i <= Math.min(1205, cursor + limit); i++) {
                BallDto ball = mock(BallDto.class);
                when(ball.seq()).thenReturn(i);
                page.add(ball);
            }
            return page;
        }).when(service).since(eq("demo"), anyLong(), anyInt());

        var result = service.allSince("demo", 0);

        assertEquals(1203, result.size());

        for (int i = 0; i < result.size(); i++)
            assertEquals(i + 1L, result.get(i).seq());
    }
}
