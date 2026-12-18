package com.polyo.polyo.score;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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

    /** 동시에 끝난 게임이 있어도 더 높은 점수만 남도록 한 문장으로 갱신한다. */
    @Modifying
    @Query(value = """
            insert into user_game_scores (user_id, normal_best_score, hard_best_score) values (:userId, 0, :score)
            on conflict (user_id) do update
            set hard_best_score = greatest(user_game_scores.hard_best_score, excluded.hard_best_score)
            """, nativeQuery = true)
    void recordHardScore(Long userId, int score);
}
