package com.polyo.polyo.ranking;

import static org.assertj.core.api.Assertions.assertThat;

import com.polyo.polyo.TestcontainersConfiguration;
import com.polyo.polyo.auth.AuthService;
import com.polyo.polyo.auth.SignupRequest;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class RankingIntegrationTest {
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired RankingService rankings;
    @Autowired AuthService auth;
    @Autowired JdbcClient jdbc;

    @BeforeEach
    void clearRecords() {
        jdbc.sql("UPDATE users SET trophy = 0").update();
        jdbc.sql("UPDATE user_game_scores SET normal_best_score = 0, hard_best_score = 0").update();
    }

    @ParameterizedTest
    @CsvSource({
            "normal, UPDATE user_game_scores SET normal_best_score = :value WHERE user_id = :id",
            "hard, UPDATE user_game_scores SET hard_best_score = :value WHERE user_id = :id",
            "trophy, UPDATE users SET trophy = :value WHERE id = :id",
    })
    void ranksOnlyPlayersWithARecord(String type, String record) {
        long unplayed = signup();
        long second = signup();
        long first = signup();
        jdbc.sql(record).param("value", 30).param("id", second).update();
        jdbc.sql(record).param("value", 60).param("id", first).update();

        RankingResponse seenByUnplayed = rankings.getRanking(type, 0, 1, unplayed);
        assertThat(seenByUnplayed.totalElements()).isEqualTo(2);
        assertThat(seenByUnplayed.totalPages()).isEqualTo(2);
        assertThat(seenByUnplayed.myRanking()).isNull();

        RankingResponse all = rankings.getRanking(type, 0, 10, second);
        assertThat(all.rankings()).extracting(RankingEntry::userId)
                .containsExactly(String.valueOf(first), String.valueOf(second));
        assertThat(all.myRanking().rank()).isEqualTo(2);
    }

    @Test
    void aRecordInOneModeDoesNotRankThePlayerInTheOthers() {
        long player = signup();
        jdbc.sql("UPDATE user_game_scores SET normal_best_score = 10 WHERE user_id = :id").param("id", player).update();

        assertThat(rankings.getRanking("normal", 0, 10, player).myRanking().rank()).isEqualTo(1);
        for (String type : new String[] {"hard", "trophy"}) {
            RankingResponse other = rankings.getRanking(type, 0, 10, player);
            assertThat(other.rankings()).isEmpty();
            assertThat(other.totalElements()).isZero();
            assertThat(other.myRanking()).isNull();
        }
    }

    private long signup() {
        String name = "ranker" + SEQUENCE.incrementAndGet();
        return Long.parseLong(auth.signup(new SignupRequest(name, "Test1234!", name)).userId());
    }
}
