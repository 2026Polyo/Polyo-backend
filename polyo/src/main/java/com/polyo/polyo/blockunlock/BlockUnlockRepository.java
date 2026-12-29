package com.polyo.polyo.blockunlock;

import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class BlockUnlockRepository {
    enum Kind { BASE, SPECIAL }

    private final JdbcClient jdbc;

    public BlockUnlockRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Takes a row lock on the user so concurrent syncs for one account run one at a time. */
    void lockUser(long userId) {
        jdbc.sql("SELECT id FROM users WHERE id = :userId FOR UPDATE")
                .param("userId", userId)
                .query(Long.class)
                .optional();
    }

    List<String> findBlockIds(long userId, Kind kind) {
        return jdbc.sql("""
                        SELECT block_id FROM user_block_unlocks
                        WHERE user_id = :userId AND kind = :kind
                        ORDER BY unlocked_at, block_id""")
                .param("userId", userId)
                .param("kind", kind.name())
                .query(String.class)
                .list();
    }

    void insertAll(long userId, Kind kind, Collection<String> blockIds) {
        for (String blockId : blockIds) {
            jdbc.sql("""
                            INSERT INTO user_block_unlocks (user_id, kind, block_id)
                            VALUES (:userId, :kind, :blockId)
                            ON CONFLICT DO NOTHING""")
                    .param("userId", userId)
                    .param("kind", kind.name())
                    .param("blockId", blockId)
                    .update();
        }
    }
}
