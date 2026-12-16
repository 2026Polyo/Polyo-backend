package com.polyo.polyo.score;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserGameScoreRepository extends JpaRepository<UserGameScore, Long> {
    Optional<UserGameScore> findByUserId(Long userId);

    @Query("select score from UserGameScore score order by score.normalBestScore desc, score.userId asc")
    List<UserGameScore> findAllRankedByNormalScore();

    @Query("select score from UserGameScore score order by score.hardBestScore desc, score.userId asc")
    List<UserGameScore> findAllRankedByHardScore();

    @Query(value = "select score from UserGameScore score join fetch score.user order by score.normalBestScore desc, score.userId asc", countQuery = "select count(score) from UserGameScore score")
    Page<UserGameScore> findRankedByNormalScore(Pageable pageable);

    @Query(value = "select score from UserGameScore score join fetch score.user order by score.hardBestScore desc, score.userId asc", countQuery = "select count(score) from UserGameScore score")
    Page<UserGameScore> findRankedByHardScore(Pageable pageable);

    @Query("select count(s) from UserGameScore s where s.normalBestScore > :score or (s.normalBestScore = :score and s.userId < :id)")
    long countAheadByNormalScore(int score, Long id);

    @Query("select count(s) from UserGameScore s where s.hardBestScore > :score or (s.hardBestScore = :score and s.userId < :id)")
    long countAheadByHardScore(int score, Long id);
}
