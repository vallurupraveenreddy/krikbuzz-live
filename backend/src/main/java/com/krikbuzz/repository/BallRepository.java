package com.krikbuzz.repository;

import com.krikbuzz.entity.Ball;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, long seq, Pageable page);
    List<Ball> findByMatchIdAndInningsNoOrderBySeqAsc(String matchId, int inningsNo);
    Optional<Ball> findTopByMatchIdOrderBySeqDesc(String matchId);
    List<Ball> findByMatchIdAndInningsNoAndOverNo(String matchId, int inningsNo, int overNo);
}
