package com.krikbuzz.repository;

import com.krikbuzz.entity.Commentary;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface CommentaryRepository extends JpaRepository<Commentary, Long> {
    List<Commentary> findByBallIdIn(Collection<Long> ballIds);
    Optional<Commentary> findByBallId(Long ballId);
}
