package com.polyo.polyo.game;

import com.polyo.polyo.blockunlock.BlockUnlockService;
import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * 일반모드 게임을 시작한다. 서버가 시드를 정하고, 덱과 들고 들어갈 특수블록이 계정에 해금된 것인지 확인한 뒤
 * 시작 정보를 보관한다. 클라이언트는 이 시작 정보로 게임을 진행하고 동작 기록을 남긴다.
 */
@Service
public class NormalGames {
    public record Started(String gameId, long seed, List<String> deck, List<String> specials,
                          List<String> unlocked) {}

    /** normal_games.setup 에 저장하는 값. */
    record StoredSetup(List<String> deck, List<String> specials, List<String> unlocked) {}

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final BlockUnlockService unlocks;
    private final SecureRandom random = new SecureRandom();

    public NormalGames(JdbcClient jdbc, JsonMapper json, BlockUnlockService unlocks) {
        this.jdbc = jdbc;
        this.json = json;
        this.unlocks = unlocks;
    }

    @Transactional
    public Started start(long userId, Deck deck) {
        var owned = unlocks.findUnlocks(userId);
        deck.validate(owned);

        // 특수블록 보상 후보를 정하는 값이므로 실제 블록 중 기본 덱이 아닌 것만 남긴다.
        List<String> unlocked = owned.base().stream()
                .filter(id -> PieceCatalog.isShape(id) && !PieceCatalog.isDefaultBlock(id))
                .toList();
        long seed = Integer.toUnsignedLong(random.nextInt());
        String gameId = UUID.randomUUID().toString();
        var setup = new StoredSetup(List.copyOf(deck.deck()), List.copyOf(deck.specials()), unlocked);
        jdbc.sql("""
                INSERT INTO normal_games (game_id, user_id, seed, setup)
                VALUES (:gameId, :userId, :seed, :setup)""")
                .param("gameId", gameId).param("userId", userId).param("seed", seed)
                .param("setup", json.writeValueAsString(setup)).update();
        return new Started(gameId, seed, setup.deck(), setup.specials(), setup.unlocked());
    }

}
