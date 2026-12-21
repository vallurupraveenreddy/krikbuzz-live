package com.krikbuzz.repository;

import com.krikbuzz.entity.CricketMatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<CricketMatch, String> {
    /** SELECT ... FOR UPDATE: serialises sequence-number allocation per match. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from CricketMatch m where m.id = :id")
    Optional<CricketMatch> lockById(@Param("id") String id);
}
