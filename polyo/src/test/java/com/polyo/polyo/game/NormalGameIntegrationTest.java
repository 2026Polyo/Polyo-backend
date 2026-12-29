package com.polyo.polyo.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.polyo.polyo.TestcontainersConfiguration;
import com.polyo.polyo.auth.JwtTokenProvider;
import com.polyo.polyo.auth.User;
import com.polyo.polyo.auth.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class NormalGameIntegrationTest {
    private static final String GAMES = "/api/v1/normal-games";
    private static final List<String> DECK = List.of(
            "square-2x2", "line-4-horizontal", "line-4-vertical", "tetromino-l-0deg", "tetromino-l-90deg",
            "tetromino-l-180deg", "tetromino-l-270deg", "tetromino-j-0deg", "tetromino-j-90deg", "tetromino-j-180deg");

    @Autowired MockMvc mvc;
    @Autowired JsonMapper json;
    @Autowired JdbcClient jdbc;
    @Autowired UserRepository users;
    @Autowired JwtTokenProvider tokens;

    @Test
    void issuesASeedAndKeepsTheSetupForUnlockedBlocks() throws Exception {
        User player = createUser();
        unlock(player, "BASE", "monomino-single");
        unlock(player, "SPECIAL", "ghost-square-2x2");
        var deck = new ArrayList<>(DECK);
        deck.set(9, "monomino-single");

        String body = start(auth(player), deck, List.of("ghost-square-2x2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deck[9]").value("monomino-single"))
                .andExpect(jsonPath("$.data.specials[0]").value("ghost-square-2x2"))
                .andExpect(jsonPath("$.data.unlocked[0]").value("monomino-single"))
                .andReturn().getResponse().getContentAsString();
        var data = json.readTree(body).path("data");
        long seed = data.path("seed").asLong();
        assertThat(seed).isBetween(0L, 4_294_967_295L);

        var stored = jdbc.sql("SELECT user_id, seed, status FROM normal_games WHERE game_id = :id")
                .param("id", data.path("gameId").asText())
                .query((rs, i) -> List.of(rs.getLong("user_id"), rs.getLong("seed"), rs.getString("status")))
                .single();
        assertThat(stored).containsExactly(player.getId(), seed, "STARTED");
    }

    @Test
    void rejectsBlocksTheAccountHasNotUnlocked() throws Exception {
        User player = createUser();
        var deck = new ArrayList<>(DECK);
        deck.set(9, "monomino-single");
        start(auth(player), deck, List.of()).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("NORMAL_GAME_BLOCK_LOCKED"));
        start(auth(player), DECK, List.of("ghost-square-2x2")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("NORMAL_GAME_BLOCK_LOCKED"));
        assertThat(gamesOf(player)).isZero();
    }

    @Test
    void rejectsMalformedDecks() throws Exception {
        String token = auth(createUser());
        var duplicated = new ArrayList<>(DECK);
        duplicated.set(9, DECK.get(0));
        var unknown = new ArrayList<>(DECK);
        unknown.set(9, "no-such-block");

        start(token, DECK.subList(0, 9), List.of()).andExpect(status().isBadRequest());
        start(token, duplicated, List.of()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("NORMAL_GAME_INVALID_DECK"));
        start(token, unknown, List.of()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("NORMAL_GAME_INVALID_DECK"));
        start(token, DECK, List.of("rainbow-square-2x2")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("NORMAL_GAME_INVALID_DECK"));
        start(token, DECK, List.of("ghost-square-2x2", "line-square-2x2", "bomb-square-2x2"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(post(GAMES).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("deck", DECK))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deckBelongsToOneAccountAndSurvivesProfileEditsAndLateImports() throws Exception {
        User player = createUser();
        String token = auth(player);
        unlock(player, "SPECIAL", "ghost-square-2x2");
        unlock(player, "BASE", "monomino-single");
        var custom = new ArrayList<>(DECK);
        custom.set(0, "monomino-single");
        saveDeck(token, custom, List.of("ghost-square-2x2"), true).andExpect(status().isOk());
        saveDeck(token, DECK, List.of(), true).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deck[0]").value("monomino-single"));

        mvc.perform(patch("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of(
                        "nickname", player.getNickname(), "avatarBlockId", "square-2x2",
                        "avatarBlockColor", "red", "avatarBackgroundColor", "#ffffff",
                        "equippedBaseBlocks", DECK, "equippedSpecialBlocks", List.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.equippedBaseBlocks", contains(custom.toArray(String[]::new))))
                .andExpect(jsonPath("$.data.equippedSpecialBlocks[0]").value("ghost-square-2x2"));
        mvc.perform(get("/api/v1/deck").header(HttpHeaders.AUTHORIZATION, auth(player)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.deck", contains(custom.toArray(String[]::new))))
                .andExpect(jsonPath("$.data.specials[0]").value("ghost-square-2x2"));
        mvc.perform(get("/api/v1/deck").header(HttpHeaders.AUTHORIZATION, auth(createUser())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.deck").isEmpty())
                .andExpect(jsonPath("$.data.specials").isEmpty());
        saveDeck(token, DECK, List.of(), false).andExpect(status().isOk());
        mvc.perform(get("/api/v1/deck").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.data.deck", contains(DECK.toArray(String[]::new))))
                .andExpect(jsonPath("$.data.specials").isEmpty());
        assertThat(gamesOf(player)).isZero();
    }

    @Test
    void deckWritesRequireLoginAndValidOwnedBlocks() throws Exception {
        mvc.perform(get("/api/v1/deck")).andExpect(status().isUnauthorized());
        saveDeck("", DECK, List.of(), false).andExpect(status().isUnauthorized());
        String token = auth(createUser());
        saveDeck(token, DECK, List.of(), false).andExpect(status().isOk());
        saveDeck(token, DECK.subList(0, 9), List.of(), false).andExpect(status().isBadRequest());
        var invalid = new ArrayList<>(DECK);
        invalid.set(0, DECK.get(1));
        saveDeck(token, invalid, List.of(), false).andExpect(status().isBadRequest());
        invalid.set(0, "monomino-single");
        saveDeck(token, invalid, List.of(), false).andExpect(status().isForbidden());
        saveDeck(token, DECK, List.of("ghost-square-2x2"), false).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/deck").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.data.deck", contains(DECK.toArray(String[]::new))))
                .andExpect(jsonPath("$.data.specials").isEmpty());
    }

    private ResultActions saveDeck(String token, List<String> deck, List<String> specials, boolean initial)
            throws Exception {
        return mvc.perform(put("/api/v1/deck").param("initializeOnly", String.valueOf(initial))
                .header(HttpHeaders.AUTHORIZATION, token).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("deck", deck, "specials", specials))));
    }

    private ResultActions start(String token, List<String> deck, List<String> specials) throws Exception {
        return mvc.perform(post(GAMES).header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("deck", deck, "specials", specials))));
    }

    private void unlock(User user, String kind, String blockId) {
        jdbc.sql("INSERT INTO user_block_unlocks (user_id, kind, block_id) VALUES (:user, :kind, :block)")
                .param("user", user.getId()).param("kind", kind).param("block", blockId).update();
    }

    private long gamesOf(User user) {
        return jdbc.sql("SELECT count(*) FROM normal_games WHERE user_id = :user")
                .param("user", user.getId()).query(Long.class).single();
    }

    private User createUser() {
        String key = UUID.randomUUID().toString().substring(0, 12);
        return users.saveAndFlush(User.create("normal-" + key, "test-password-hash", "normal-" + key));
    }

    private String auth(User user) {
        return "Bearer " + tokens.create(user);
    }
}
