package com.krikbuzz.repository;

import com.krikbuzz.entity.Prediction;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    List<Prediction> findByMatchIdAndInningsNoAndOverNoAndPointsIsNull(String matchId, int inningsNo, int overNo);
    List<Prediction> findByMatchIdAndUserIdOrderByIdDesc(String matchId, Long userId);

    @Query("select p.user.id, p.user.name, sum(p.points), sum(case when p.points = 10 then 1 else 0 end), count(p) " +
           "from Prediction p where p.matchId = :matchId and p.points is not null " +
           "group by p.user.id, p.user.name order by sum(p.points) desc, p.user.name asc")
    List<Object[]> leaderboard(@Param("matchId") String matchId);
}
