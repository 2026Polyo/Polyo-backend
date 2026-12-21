package com.polyo.polyo.game;

import static com.polyo.polyo.game.NormalGameErrorCode.NORMAL_GAME_BLOCK_LOCKED;
import static com.polyo.polyo.game.NormalGameErrorCode.NORMAL_GAME_INVALID_DECK;

import com.polyo.polyo.blockunlock.BlockUnlockService;
import com.polyo.polyo.common.error.ApiException;
import java.security.SecureRandom;
import java.util.HashSet;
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
    /** 프론트의 MAX_BASE_DECK. 새 게임은 기본 블록 덱이 꼭 이만큼 있어야 시작된다. */
    static final int DECK_SIZE = 10;
    /** 프론트의 MAX_LOADOUT. */
    static final int MAX_SPECIALS = 2;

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
    public Started start(long userId, List<String> deck, List<String> specials) {
        validateShape(deck, specials);
        var owned = unlocks.findUnlocks(userId);
        var ownedBase = new HashSet<>(owned.base());
        var ownedSpecial = new HashSet<>(owned.special());
        boolean locked = deck.stream().anyMatch(id -> !PieceCatalog.isDefaultBlock(id) && !ownedBase.contains(id))
                || specials.stream().anyMatch(id -> !ownedSpecial.contains(id));
        if (locked) throw new ApiException(NORMAL_GAME_BLOCK_LOCKED);

        // 특수블록 보상 후보를 정하는 값이므로 실제 블록 중 기본 덱이 아닌 것만 남긴다.
        List<String> unlocked = owned.base().stream()
                .filter(id -> PieceCatalog.isShape(id) && !PieceCatalog.isDefaultBlock(id))
                .toList();
        long seed = Integer.toUnsignedLong(random.nextInt());
        String gameId = UUID.randomUUID().toString();
        var setup = new StoredSetup(List.copyOf(deck), List.copyOf(specials), unlocked);
        jdbc.sql("""
                INSERT INTO normal_games (game_id, user_id, seed, setup)
                VALUES (:gameId, :userId, :seed, :setup)""")
                .param("gameId", gameId).param("userId", userId).param("seed", seed)
                .param("setup", json.writeValueAsString(setup)).update();
        return new Started(gameId, seed, setup.deck(), setup.specials(), setup.unlocked());
    }

    private static void validateShape(List<String> deck, List<String> specials) {
        boolean deckValid = deck.size() == DECK_SIZE && new HashSet<>(deck).size() == deck.size()
                && deck.stream().allMatch(PieceCatalog::isShape);
        boolean specialsValid = specials.size() <= MAX_SPECIALS && new HashSet<>(specials).size() == specials.size()
                && specials.stream().allMatch(PieceCatalog::isSpecialBlock);
        if (!deckValid || !specialsValid) throw new ApiException(NORMAL_GAME_INVALID_DECK);
    }
}
