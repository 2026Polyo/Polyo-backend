package com.polyo.polyo.game;

import static org.assertj.core.api.Assertions.assertThat;

import com.polyo.polyo.TestcontainersConfiguration;
import com.polyo.polyo.auth.User;
import com.polyo.polyo.auth.UserRepository;
import com.polyo.polyo.shop.service.ThemeEquipmentService;
import com.polyo.polyo.matchroom.dto.CreateMatchRoomRequest;
import com.polyo.polyo.matchroom.dto.MatchRoomUser;
import com.polyo.polyo.matchroom.entity.MatchRoomStatus;
import com.polyo.polyo.matchroom.repository.MatchRoomRepository;
import com.polyo.polyo.matchroom.service.MatchRoomService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.game.auth-timeout-ms=1000", "app.game.abandon-grace-ms=" + GameSocketTests.ABANDON_GRACE_MS})
@Import(TestcontainersConfiguration.class)
class GameSocketTests {
    static final long ABANDON_GRACE_MS = 1000;
    private static final AtomicInteger SEQUENCE = new AtomicInteger(1000);

    @LocalServerPort int port;
    @Autowired MatchRoomService rooms;
    @Autowired MatchRoomRepository repository;
    @Autowired UserRepository users;
    @Autowired JsonMapper json;
    @Autowired JdbcClient jdbc;
    @Autowired ThemeEquipmentService themes;
    @Value("${app.auth.jwt-secret}") String secret;

    private final class Client extends TextWebSocketHandler {
        final BlockingQueue<JsonNode> received = new LinkedBlockingQueue<>();
        final CompletableFuture<CloseStatus> closed = new CompletableFuture<>();
        final MatchRoomUser user;
        WebSocketSession session;

        Client(MatchRoomUser user, long roomId) throws Exception {
            this.user = user;
            session = new StandardWebSocketClient()
                    .execute(this, "ws://localhost:" + port + "/ws/match/" + roomId).get(5, TimeUnit.SECONDS);
        }

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) {
            received.add(json.readTree(message.getPayload()));
        }

        @Override
        public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
            closed.complete(status);
        }

        CloseStatus awaitClose() throws Exception {
            return closed.get(5, TimeUnit.SECONDS);
        }

        void send(Map<String, Object> message) throws Exception {
            session.sendMessage(new TextMessage(json.writeValueAsString(message)));
        }

        void authenticate() throws Exception {
            send(Map.of("type", "AUTH", "token", token(user)));
        }

        JsonNode next(String type) throws Exception {
            return until(type).getLast();
        }

        /** Everything received up to and including the next message of this type, oldest first. */
        List<JsonNode> until(String type) throws Exception {
            List<JsonNode> messages = new ArrayList<>();
            for (;;) {
                JsonNode message = received.poll(5, TimeUnit.SECONDS);
                assertThat(message).as("waiting for " + type).isNotNull();
                messages.add(message);
                if (type.equals(message.path("type").asString())) {
                    return messages;
                }
            }
        }
    }

    private MatchRoomUser newUser() {
        int id = SEQUENCE.incrementAndGet();
        return new MatchRoomUser(String.valueOf(id), "user" + id);
    }

    /** A user stored in the users table, for tests that read or change what is saved about them. */
    private MatchRoomUser storedUser() {
        int sequence = SEQUENCE.incrementAndGet();
        User user = users.save(User.create("trophy" + sequence, "password", "trophy" + sequence));
        return new MatchRoomUser(String.valueOf(user.getId()), user.getNickname());
    }

    private int trophiesOf(MatchRoomUser user) {
        return users.findById(Long.valueOf(user.id())).orElseThrow().getTrophy();
    }

    private String token(MatchRoomUser user) {
        return Jwts.builder().subject(user.id()).claim("nickname", user.nickname())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private long fullRoom(MatchRoomUser host, MatchRoomUser guest) {
        long roomId = rooms.create(new CreateMatchRoomRequest("대전", false), host).roomId();
        rooms.joinById(roomId, guest);
        return roomId;
    }

    /** Guest readies, host starts; returns the first STATE the host sees. */
    private JsonNode startGame(Client host, Client guest) throws Exception {
        guest.send(Map.of("type", "READY", "ready", true));
        waitForReady(host, guest.user.id());
        host.send(Map.of("type", "START"));
        guest.next("STATE");
        return host.next("STATE");
    }

    private JsonNode waitForReady(Client client, String userId) throws Exception {
        for (;;) {
            JsonNode waiting = client.next("WAITING");
            if (waiting.path("readyUserIds").toString().contains("\"" + userId + "\"")) {
                return waiting;
            }
        }
    }

    /** A CURSOR message. Built on a HashMap because Map.of rejects the nulls that mean "nothing here". */
    private static Map<String, Object> cursor(Object pieceUid, Object row, Object col) {
        Map<String, Object> message = new HashMap<>();
        message.put("type", "CURSOR");
        message.put("pieceUid", pieceUid);
        message.put("row", row);
        message.put("col", col);
        return message;
    }

    private static List<String> types(List<JsonNode> messages) {
        return messages.stream().map(message -> message.path("type").asString()).toList();
    }

    @Test
    void gameStartsWhenHostStartsAndAppliesMoves() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);

        host.authenticate();
        assertThat(host.next("WAITING").path("connectedUserIds").size()).isEqualTo(1);
        guest.authenticate();
        guest.next("WAITING");
        JsonNode state = startGame(host, guest);

        assertThat(state.path("status").asString()).isEqualTo("PLAYING");
        assertThat(state.path("tray").size()).isEqualTo(5);
        assertThat(state.path("players").size()).isEqualTo(2);
        // Users who are not stored have nothing equipped.
        state.path("players").forEach(player ->
                assertThat(player.path("themeId").asString()).isEqualTo(ThemeEquipmentService.CLASSIC_THEME));
        assertThat(state.path("turnRemainingMs").asLong()).isBetween(1L, 10_000L);
        assertThat(repository.findById(roomId).orElseThrow().status()).isEqualTo(MatchRoomStatus.PLAYING);

        boolean hostFirst = hostUser.id().equals(state.path("turnUserId").asString());
        Client mover = hostFirst ? host : guest;
        Client waiter = hostFirst ? guest : host;
        JsonNode piece = state.path("tray").get(0);

        waiter.send(Map.of("type", "PLACE", "pieceUid", piece.path("uid").asString(), "row", 0, "col", 0));
        assertThat(waiter.next("ERROR").path("code").asString()).isEqualTo("NOT_YOUR_TURN");
        mover.send(Map.of("type", "PLACE", "pieceUid", "nope", "row", 0, "col", 0));
        assertThat(mover.next("ERROR").path("code").asString()).isEqualTo("PIECE_NOT_AVAILABLE");

        mover.send(Map.of("type", "PLACE", "pieceUid", piece.path("uid").asString(), "row", 0, "col", 0));
        JsonNode afterMove = waiter.next("STATE");
        assertThat(afterMove.path("turnUserId").asString()).isEqualTo(waiter.user.id());
        assertThat(afterMove.path("tray").get(0).isNull()).isTrue();
        assertThat(afterMove.path("lastMove").path("userId").asString()).isEqualTo(mover.user.id());

        mover.send(Map.of("type", "FORFEIT"));
        JsonNode finished = waiter.next("STATE");
        assertThat(finished.path("status").asString()).isEqualTo("FINISHED");
        assertThat(finished.path("winnerUserId").asString()).isEqualTo(waiter.user.id());
        assertThat(finished.path("finishReason").asString()).isEqualTo("FORFEIT");
        assertThat(repository.findById(roomId).orElseThrow().status()).isEqualTo(MatchRoomStatus.FULL);
    }

    @Test
    void finishedGameKeepsTheRoomForTheNextGame() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");
        JsonNode first = startGame(host, guest);
        Client mover = hostUser.id().equals(first.path("turnUserId").asString()) ? host : guest;
        mover.send(Map.of("type", "PLACE", "pieceUid", first.path("tray").get(0).path("uid").asString(),
                "row", 0, "col", 0));
        host.next("STATE");
        guest.next("STATE");
        guest.send(Map.of("type", "FORFEIT"));

        // The result comes first, then the waiting room both players are back in, with nobody ready.
        List<JsonNode> afterGame = host.until("WAITING");
        assertThat(types(afterGame)).containsExactly("STATE", "WAITING");
        assertThat(afterGame.getFirst().path("status").asString()).isEqualTo("FINISHED");
        JsonNode waiting = afterGame.getLast();
        assertThat(waiting.path("connectedUserIds").size()).isEqualTo(2);
        assertThat(waiting.path("readyUserIds").size()).isZero();
        assertThat(waiting.path("members").size()).isEqualTo(2);
        assertThat(types(guest.until("WAITING"))).containsExactly("STATE", "WAITING");
        assertThat(repository.findById(roomId).orElseThrow().status()).isEqualTo(MatchRoomStatus.FULL);
        assertThat(rooms.membersOf(roomId, hostUser)).hasSize(2);

        // The same room plays again, from scratch, once the guest readies and the host starts.
        host.send(Map.of("type", "START"));
        assertThat(host.next("ERROR").path("code").asString()).isEqualTo("OPPONENT_NOT_READY");
        JsonNode next = startGame(host, guest);
        assertThat(next.path("status").asString()).isEqualTo("PLAYING");
        assertThat(next.path("lastMove").isNull()).isTrue();
        for (JsonNode player : next.path("players")) {
            assertThat(player.path("score").asInt()).isZero();
            for (JsonNode row : player.path("board")) {
                row.forEach(cell -> assertThat(cell.isNull()).isTrue());
            }
        }
        assertThat(repository.findById(roomId).orElseThrow().status()).isEqualTo(MatchRoomStatus.PLAYING);

        host.send(Map.of("type", "FORFEIT"));
        assertThat(guest.next("STATE").path("winnerUserId").asString()).isEqualTo(guestUser.id());
    }

    @Test
    void winnerGainsTrophiesEachGameAndTheLoserKeepsTheirs() throws Exception {
        MatchRoomUser hostUser = storedUser();
        MatchRoomUser guestUser = storedUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");

        JsonNode playing = startGame(host, guest);
        assertThat(playing.path("trophyReward").isNull()).isTrue();
        guest.send(Map.of("type", "FORFEIT"));
        JsonNode finished = host.next("STATE");
        guest.next("STATE");
        JsonNode reward = finished.path("trophyReward");
        assertThat(reward.path("userId").asString()).isEqualTo(hostUser.id());
        assertThat(reward.path("gained").asInt()).isEqualTo(TrophyService.TROPHIES_PER_WIN);
        assertThat(reward.path("trophy").asInt()).isEqualTo(TrophyService.TROPHIES_PER_WIN);
        assertThat(trophiesOf(hostUser)).isEqualTo(TrophyService.TROPHIES_PER_WIN);
        assertThat(trophiesOf(guestUser)).isZero();

        // A rematch in the same room adds to the total; the game is reset but the trophies are not.
        host.next("WAITING");
        guest.next("WAITING");
        JsonNode rematch = startGame(host, guest);
        assertThat(rematch.path("trophyReward").isNull()).isTrue();
        guest.send(Map.of("type", "FORFEIT"));
        assertThat(host.next("STATE").path("trophyReward").path("trophy").asInt())
                .isEqualTo(2 * TrophyService.TROPHIES_PER_WIN);
        assertThat(trophiesOf(hostUser)).isEqualTo(2 * TrophyService.TROPHIES_PER_WIN);
        assertThat(trophiesOf(guestUser)).isZero();
    }

    @Test
    void eachPlayerCarriesTheThemeTheyEquippedWhenTheGameStarted() throws Exception {
        MatchRoomUser hostUser = storedUser();
        MatchRoomUser guestUser = storedUser();
        jdbc.sql("INSERT INTO theme_order_history (user_id, theme_id, paid_coin) VALUES (:userId, 'theme_neon', 0)")
                .param("userId", Long.parseLong(hostUser.id())).update();
        themes.equip(Long.parseLong(hostUser.id()), "theme_neon");
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");

        JsonNode state = startGame(host, guest);
        assertThat(themeIdsByUser(state)).containsExactlyInAnyOrderEntriesOf(
                Map.of(hostUser.id(), "theme_neon", guestUser.id(), ThemeEquipmentService.CLASSIC_THEME));

        // Both screens get both themes, and a change made mid-game waits for the next game.
        themes.equip(Long.parseLong(hostUser.id()), ThemeEquipmentService.CLASSIC_THEME);
        host.session.close();
        Client hostAgain = new Client(hostUser, roomId);
        hostAgain.authenticate();
        assertThat(themeIdsByUser(hostAgain.next("STATE"))).containsEntry(hostUser.id(), "theme_neon");
        guest.send(Map.of("type", "FORFEIT"));
        hostAgain.until("WAITING");
        guest.until("WAITING");

        JsonNode rematch = startGame(hostAgain, guest);
        assertThat(themeIdsByUser(rematch)).containsEntry(hostUser.id(), ThemeEquipmentService.CLASSIC_THEME);
    }

    private static Map<String, String> themeIdsByUser(JsonNode state) {
        Map<String, String> themeIds = new HashMap<>();
        state.path("players").forEach(player ->
                themeIds.put(player.path("userId").asString(), player.path("themeId").asString()));
        return themeIds;
    }

    @Test
    void afterTheGamePlayersMayComeBackOrLeave() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");
        startGame(host, guest);
        host.send(Map.of("type", "FORFEIT"));
        host.until("WAITING");
        guest.until("WAITING");

        // A player who comes back after the game finds the waiting room, not the old result.
        host.session.close();
        assertThat(guest.next("WAITING").path("connectedUserIds").size()).isEqualTo(1);
        Client hostAgain = new Client(hostUser, roomId);
        hostAgain.authenticate();
        assertThat(types(hostAgain.until("WAITING"))).containsExactly("WAITING");
        guest.next("WAITING");

        // Leaving and deleting work as they do before a game.
        rooms.leave(roomId, guestUser);
        assertThat(guest.next("ROOM_CLOSED").path("reason").asString()).isEqualTo("LEFT_ROOM");
        assertThat(hostAgain.next("WAITING").path("members").size()).isEqualTo(1);
        assertThat(repository.findById(roomId).orElseThrow().status()).isEqualTo(MatchRoomStatus.WAITING);
        rooms.delete(roomId, hostUser);
        assertThat(hostAgain.next("ROOM_CLOSED").path("reason").asString()).isEqualTo("ROOM_DELETED");
        assertThat(repository.findById(roomId)).isEmpty();
    }

    @Test
    void reconnectingPlayerGetsTheCurrentGame() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");
        String firstTray = startGame(host, guest).path("tray").toString();

        host.session.close();
        Client again = new Client(hostUser, roomId);
        again.authenticate();

        assertThat(again.next("STATE").path("tray").toString()).isEqualTo(firstTray);
        guest.send(Map.of("type", "FORFEIT"));
        again.next("STATE");
    }

    @Test
    void onlyTheHostStartsAndOnlyOnceTheGuestIsReady() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        host.next("WAITING");
        guest.authenticate();

        // Both connected is no longer enough to start.
        JsonNode waiting = host.next("WAITING");
        assertThat(waiting.path("connectedUserIds").size()).isEqualTo(2);
        assertThat(waiting.path("hostUserId").asString()).isEqualTo(hostUser.id());
        assertThat(waiting.path("members").size()).isEqualTo(2);
        assertThat(waiting.path("readyUserIds").size()).isZero();
        assertThat(repository.findById(roomId).orElseThrow().status()).isEqualTo(MatchRoomStatus.FULL);

        host.send(Map.of("type", "START"));
        assertThat(host.next("ERROR").path("code").asString()).isEqualTo("OPPONENT_NOT_READY");
        guest.send(Map.of("type", "START"));
        assertThat(guest.next("ERROR").path("code").asString()).isEqualTo("NOT_HOST");
        host.send(Map.of("type", "READY", "ready", true));
        assertThat(host.next("ERROR").path("code").asString()).isEqualTo("HOST_CANNOT_READY");
        guest.send(Map.of("type", "READY", "ready", "yes"));
        assertThat(guest.next("ERROR").path("code").asString()).isEqualTo("INVALID_MESSAGE");

        guest.send(Map.of("type", "READY", "ready", true));
        waitForReady(host, guestUser.id());
        guest.send(Map.of("type", "READY", "ready", false));
        assertThat(host.next("WAITING").path("readyUserIds").size()).isZero();

        // A guest who drops must ready again.
        guest.send(Map.of("type", "READY", "ready", true));
        waitForReady(host, guestUser.id());
        guest.session.close();
        assertThat(host.next("WAITING").path("readyUserIds").size()).isZero();
        Client again = new Client(guestUser, roomId);
        again.authenticate();
        again.next("WAITING");
        host.send(Map.of("type", "START"));
        assertThat(host.next("ERROR").path("code").asString()).isEqualTo("OPPONENT_NOT_READY");

        assertThat(startGame(host, again).path("status").asString()).isEqualTo("PLAYING");
        assertThat(repository.findById(roomId).orElseThrow().status()).isEqualTo(MatchRoomStatus.PLAYING);
        host.send(Map.of("type", "START"));
        assertThat(host.next("ERROR").path("code").asString()).isEqualTo("GAME_ALREADY_STARTED");
        again.send(Map.of("type", "READY", "ready", false));
        assertThat(again.next("ERROR").path("code").asString()).isEqualTo("GAME_ALREADY_STARTED");

        again.send(Map.of("type", "FORFEIT"));
        host.next("STATE");
    }

    @Test
    void startFailsWhileTheGuestIsAway() throws Exception {
        MatchRoomUser hostUser = newUser();
        long roomId = fullRoom(hostUser, newUser());
        Client host = new Client(hostUser, roomId);
        host.authenticate();
        host.next("WAITING");

        host.send(Map.of("type", "START"));

        assertThat(host.next("ERROR").path("code").asString()).isEqualTo("OPPONENT_NOT_CONNECTED");
    }

    @Test
    void emotesAreRelayedToBothPlayersAndThrottled() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");

        host.send(Map.of("type", "EMOTE", "emote", "laugh"));
        JsonNode relayed = guest.next("EMOTE");
        assertThat(relayed.path("userId").asString()).isEqualTo(hostUser.id());
        assertThat(relayed.path("emote").asString()).isEqualTo("laugh");
        assertThat(host.next("EMOTE").path("emote").asString()).isEqualTo("laugh");

        // Sent within the interval: dropped without an error.
        host.send(Map.of("type", "EMOTE", "emote", "sad"));
        Thread.sleep(600);
        host.send(Map.of("type", "EMOTE", "emote", "cool"));
        assertThat(guest.next("EMOTE").path("emote").asString()).isEqualTo("cool");

        guest.send(Map.of("type", "EMOTE", "emote", "heart"));
        assertThat(guest.next("ERROR").path("code").asString()).isEqualTo("INVALID_EMOTE");
        guest.send(Map.of("type", "EMOTE"));
        assertThat(guest.next("ERROR").path("code").asString()).isEqualTo("INVALID_MESSAGE");
    }

    @Test
    void cursorsReachOnlyTheOpponentDuringTheSendersTurn() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");
        JsonNode state = startGame(host, guest);
        boolean hostFirst = hostUser.id().equals(state.path("turnUserId").asString());
        Client mover = hostFirst ? host : guest;
        Client waiter = hostFirst ? guest : host;
        String uid = state.path("tray").get(0).path("uid").asString();

        // The server fills in userId, whatever the client claims.
        Map<String, Object> aim = cursor(uid, 3, 5);
        aim.put("userId", waiter.user.id());
        mover.send(aim);
        // Sent within the interval: dropped.
        mover.send(cursor(uid, 4, 4));
        JsonNode relayed = waiter.next("CURSOR");
        assertThat(relayed.path("userId").asString()).isEqualTo(mover.user.id());
        assertThat(relayed.path("pieceUid").asString()).isEqualTo(uid);
        assertThat(relayed.path("row").asInt()).isEqualTo(3);
        assertThat(relayed.path("col").asInt()).isEqualTo(5);

        // Held off the board, then let go: relayed as explicit nulls.
        Thread.sleep(100);
        mover.send(cursor(uid, null, null));
        JsonNode offBoard = waiter.next("CURSOR");
        assertThat(offBoard.path("pieceUid").asString()).isEqualTo(uid);
        assertThat(offBoard.path("row").isNull()).isTrue();
        assertThat(offBoard.path("col").isNull()).isTrue();
        Thread.sleep(100);
        mover.send(cursor(null, null, null));
        JsonNode released = waiter.next("CURSOR");
        assertThat(released.path("pieceUid").isNull()).isTrue();
        assertThat(released.path("row").isNull()).isTrue();
        assertThat(released.path("col").isNull()).isTrue();

        // Not the waiter's turn: dropped. The emote after it arrives once everything before it has.
        waiter.send(cursor(uid, 1, 1));
        waiter.send(Map.of("type", "EMOTE", "emote", "smile"));
        // The mover hears neither its own cursors nor the waiter's.
        assertThat(types(mover.until("EMOTE"))).doesNotContain("CURSOR", "ERROR");
        assertThat(types(waiter.until("EMOTE"))).doesNotContain("CURSOR", "ERROR");

        mover.send(Map.of("type", "FORFEIT"));
        waiter.next("STATE");
    }

    @Test
    void cursorsOutsideAGameOrMalformedAreDroppedWithoutAnError() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");

        // No game yet. The emote's echo arrives once everything the cursor caused has.
        host.send(cursor("p-1", 3, 5));
        host.send(Map.of("type", "EMOTE", "emote", "smile"));
        assertThat(types(guest.until("EMOTE"))).doesNotContain("CURSOR");
        assertThat(types(host.until("EMOTE"))).doesNotContain("CURSOR", "ERROR");

        JsonNode state = startGame(host, guest);
        Client mover = hostUser.id().equals(state.path("turnUserId").asString()) ? host : guest;
        Client waiter = mover == host ? guest : host;
        String uid = state.path("tray").get(0).path("uid").asString();
        mover.send(cursor(uid, 99, 0));
        mover.send(cursor(uid, 0, -9));
        mover.send(cursor(uid, null, 0));
        mover.send(cursor(123, 0, 0));
        mover.send(cursor("p".repeat(65), 0, 0));
        mover.send(cursor(uid, "3", 0));
        mover.send(cursor(uid, 1.5, 0));
        mover.send(Map.of("type", "CURSOR"));
        // The edges of the range are fine.
        mover.send(cursor(uid, -8, 7));
        JsonNode relayed = waiter.next("CURSOR");
        assertThat(relayed.path("row").asInt()).isEqualTo(-8);
        assertThat(relayed.path("col").asInt()).isEqualTo(7);
        // Sent once the relay arrived, so it lands after any ERROR the mover got. The guest emotes
        // because the host just did and would be throttled.
        guest.send(Map.of("type", "EMOTE", "emote", "wow"));
        assertThat(types(mover.until("EMOTE"))).doesNotContain("CURSOR", "ERROR");

        // Once the game is over a cursor is dropped quietly too: the unknown emote's ERROR is the first one back.
        mover.send(Map.of("type", "FORFEIT"));
        waiter.next("STATE");
        mover.send(cursor(uid, 0, 0));
        mover.send(Map.of("type", "EMOTE", "emote", "heart"));
        assertThat(mover.next("ERROR").path("code").asString()).isEqualTo("INVALID_EMOTE");
    }

    @Test
    void rejectsBadTokensAndOutsiders() throws Exception {
        MatchRoomUser hostUser = newUser();
        long roomId = fullRoom(hostUser, newUser());

        Client anonymous = new Client(hostUser, roomId);
        anonymous.send(Map.of("type", "AUTH", "token", "not-a-token"));
        assertThat(anonymous.next("ERROR").path("code").asString()).isEqualTo("UNAUTHENTICATED");

        Client outsider = new Client(newUser(), roomId);
        outsider.authenticate();
        assertThat(outsider.next("ERROR").path("code").asString()).isEqualTo("ROOM_MEMBER_ONLY");

        Client noRoom = new Client(hostUser, 99_999_999L);
        noRoom.authenticate();
        assertThat(noRoom.next("ERROR").path("code").asString()).isEqualTo("ROOM_NOT_FOUND");
    }

    @Test
    void deletingTheRoomClosesWaitingSockets() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        host.authenticate();
        host.next("WAITING");

        rooms.delete(roomId, hostUser);

        assertThat(host.next("ROOM_CLOSED").path("reason").asString()).isEqualTo("ROOM_DELETED");
        assertThat(host.awaitClose()).isEqualTo(CloseStatus.NORMAL);
        Client guest = new Client(guestUser, roomId);
        guest.authenticate();
        assertThat(guest.next("ERROR").path("code").asString()).isEqualTo("ROOM_NOT_FOUND");
    }

    @Test
    void hostLeavingClosesTheRoom() throws Exception {
        MatchRoomUser hostUser = newUser();
        long roomId = rooms.create(new CreateMatchRoomRequest("대전", false), hostUser).roomId();
        Client host = new Client(hostUser, roomId);
        host.authenticate();
        host.next("WAITING");

        rooms.leave(roomId, hostUser);

        assertThat(host.next("ROOM_CLOSED").path("reason").asString()).isEqualTo("ROOM_DELETED");
        host.awaitClose();
        assertThat(repository.findById(roomId)).isEmpty();
    }

    @Test
    void guestLeavingClosesTheirSocketAndFreesTheSeat() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client guest = new Client(guestUser, roomId);
        guest.authenticate();
        guest.next("WAITING");

        rooms.leave(roomId, guestUser);

        assertThat(guest.next("ROOM_CLOSED").path("reason").asString()).isEqualTo("LEFT_ROOM");
        guest.awaitClose();
        assertThat(repository.findById(roomId).orElseThrow().status()).isEqualTo(MatchRoomStatus.WAITING);

        Client again = new Client(guestUser, roomId);
        again.authenticate();
        assertThat(again.next("ERROR").path("code").asString()).isEqualTo("ROOM_MEMBER_ONLY");

        // The host alone must not start a game.
        Client host = new Client(hostUser, roomId);
        host.authenticate();
        assertThat(host.next("WAITING").path("connectedUserIds").size()).isEqualTo(1);
    }

    @Test
    void hostHearsWhenAGuestWhoNeverConnectedLeaves() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        host.authenticate();
        host.next("WAITING");

        rooms.leave(roomId, guestUser);

        assertThat(host.next("WAITING").path("connectedUserIds").size()).isEqualTo(1);
        assertThat(host.closed).isNotDone();
    }

    @Test
    void roomIsDeletedOnceNeitherPlayerIsConnected() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");

        // One player away is not enough, however long it lasts.
        host.session.close();
        assertThat(guest.next("WAITING").path("connectedUserIds").size()).isEqualTo(1);
        Thread.sleep(ABANDON_GRACE_MS * 2);
        assertThat(repository.findById(roomId)).isPresent();

        guest.session.close();
        guest.awaitClose();
        // Kept through the grace period, so a refresh or reconnect finds it.
        assertThat(repository.findById(roomId)).isPresent();
        awaitDeleted(roomId);

        Client back = new Client(hostUser, roomId);
        back.authenticate();
        assertThat(back.next("ERROR").path("code").asString()).isEqualTo("ROOM_NOT_FOUND");
    }

    @Test
    void reconnectingWithinTheGracePeriodKeepsTheRoom() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");
        host.session.close();
        guest.next("WAITING");
        guest.session.close();
        guest.awaitClose();

        Client hostAgain = new Client(hostUser, roomId);
        hostAgain.authenticate();
        hostAgain.next("WAITING");
        Thread.sleep(ABANDON_GRACE_MS * 2);

        assertThat(repository.findById(roomId)).isPresent();
        assertThat(hostAgain.closed).isNotDone();
    }

    @Test
    void runningGameKeepsTheRoomWithNobodyConnected() throws Exception {
        MatchRoomUser hostUser = newUser();
        MatchRoomUser guestUser = newUser();
        long roomId = fullRoom(hostUser, guestUser);
        Client host = new Client(hostUser, roomId);
        Client guest = new Client(guestUser, roomId);
        host.authenticate();
        guest.authenticate();
        guest.next("WAITING");
        startGame(host, guest);

        host.session.close();
        guest.next("STATE");
        guest.session.close();
        guest.awaitClose();
        Thread.sleep(ABANDON_GRACE_MS * 2);
        assertThat(repository.findById(roomId).orElseThrow().status()).isEqualTo(MatchRoomStatus.PLAYING);

        // After the game, leaving works as in the waiting room.
        Client guestAgain = new Client(guestUser, roomId);
        guestAgain.authenticate();
        guestAgain.next("STATE");
        guestAgain.send(Map.of("type", "FORFEIT"));
        guestAgain.until("WAITING");
        guestAgain.session.close();
        guestAgain.awaitClose();
        awaitDeleted(roomId);
    }

    private void awaitDeleted(long roomId) throws InterruptedException {
        long deadline = System.currentTimeMillis() + ABANDON_GRACE_MS + 5_000;
        while (repository.findById(roomId).isPresent()) {
            assertThat(System.currentTimeMillis()).as("waiting for room " + roomId + " to be deleted")
                    .isLessThan(deadline);
            Thread.sleep(100);
        }
    }

    @Test
    void socketWithoutAuthIsClosedAfterTimeout() throws Exception {
        long roomId = rooms.create(new CreateMatchRoomRequest("대전", false), newUser()).roomId();
        Client silent = new Client(newUser(), roomId);

        assertThat(silent.next("ERROR").path("code").asString()).isEqualTo("AUTH_TIMEOUT");
        assertThat(silent.awaitClose()).isEqualTo(CloseStatus.POLICY_VIOLATION);
    }
}
