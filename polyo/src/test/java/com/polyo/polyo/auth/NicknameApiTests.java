package com.polyo.polyo.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.polyo.polyo.TestcontainersConfiguration;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class NicknameApiTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired JwtTokenProvider tokens;

    @Test
    void signupRejectsAnInappropriateNickname() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "loginId", "nick" + suffix(), "password", "Test1234!", "nickname", "시1발"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INAPPROPRIATE_NICKNAME"));
    }

    @Test
    void profileUpdateAppliesTheSameRules() throws Exception {
        User user = user("n" + suffix());
        String renamed = "r" + suffix();

        updateNickname(user, "씨발놈").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INAPPROPRIATE_NICKNAME"));
        updateNickname(user, "시 발").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_NICKNAME"));
        updateNickname(user, " " + renamed + " ").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value(renamed));
    }

    @Test
    void profileUpdateRejectsATakenNicknameWithSurroundingSpaces() throws Exception {
        User other = user("n" + suffix());

        updateNickname(user("n" + suffix()), " " + other.getNickname()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_NICKNAME"));
    }

    @Test
    void profileUpdateKeepsANicknameFromBeforeTheRules() throws Exception {
        String old = "old " + suffix();

        updateNickname(user(old), old).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value(old));
    }

    private User user(String nickname) {
        return users.save(User.create("nick" + suffix(), "unused", nickname));
    }

    private ResultActions updateNickname(User user, String nickname) throws Exception {
        return mvc.perform(patch("/api/v1/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.create(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "nickname", nickname,
                        "avatarBlockId", "tetromino-t-down",
                        "avatarBlockColor", "cyan",
                        "avatarBackgroundColor", "#d9f4ff",
                        "equippedBaseBlocks", List.of("tetromino-t-down"),
                        "equippedSpecialBlocks", List.of()))));
    }

    private static String suffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
