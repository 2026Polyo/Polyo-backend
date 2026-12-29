package com.polyo.polyo.shop.service;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChristmasGiftService {
    public static final String THEME = "theme_christmas";
    private static final int REQUIRED_GAMES = 3;
    private final JdbcClient jdbc;

    public ChristmasGiftService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void recordCompletion(long userId, UUID completionId) {
        lockPlayer(userId);
        if (eligible(userId)) return;
        jdbc.sql("""
                INSERT INTO christmas_completions (user_id, completion_id)
                VALUES (:user, :id) ON CONFLICT DO NOTHING
                """).param("user", userId).param("id", completionId).update();
    }

    public void lockPlayer(long userId) {
        jdbc.sql("SELECT id FROM users WHERE id = :user FOR UPDATE")
                .param("user", userId).query(Long.class).single();
    }

    public boolean eligible(long userId) {
        return jdbc.sql("SELECT COUNT(*) FROM christmas_completions WHERE user_id = :user")
                .param("user", userId).query(Integer.class).single() >= REQUIRED_GAMES;
    }
}
