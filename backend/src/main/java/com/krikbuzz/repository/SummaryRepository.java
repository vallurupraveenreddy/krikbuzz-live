package com.krikbuzz.repository;

import com.krikbuzz.entity.InningsSummary;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface SummaryRepository extends JpaRepository<InningsSummary, Long> {
    List<InningsSummary> findByMatchIdOrderByInningsNoDesc(String matchId);
    Optional<InningsSummary> findByMatchIdAndInningsNo(String matchId, int inningsNo);
}
