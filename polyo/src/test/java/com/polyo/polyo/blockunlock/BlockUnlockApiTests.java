package com.polyo.polyo.blockunlock;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.polyo.polyo.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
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
class BlockUnlockApiTests {
    private static final String PATH = "/api/v1/block-unlocks";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test
    void keepsTheUnionOfEverySyncPerAccount() throws Exception {
        String token = signupAndLogin();
        String other = signupAndLogin();

        sync(token, List.of("tetromino-t-down", "tetromino-t-down"), List.of("ghost-square-2x2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.base", contains("tetromino-t-down")))
                .andExpect(jsonPath("$.data.special", contains("ghost-square-2x2")));

        // A device that has unlocked something else gets the merged set back.
        sync(token, List.of("square-3x3"), List.of())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.base", contains("tetromino-t-down", "square-3x3")))
                .andExpect(jsonPath("$.data.special", contains("ghost-square-2x2")));

        // Another account sees none of it.
        sync(other, List.of(), List.of())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.base").isEmpty())
                .andExpect(jsonPath("$.data.special").isEmpty());
    }

    @Test
    void treatsMissingListsAsEmpty() throws Exception {
        mvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + signupAndLogin())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.base").isEmpty())
                .andExpect(jsonPath("$.data.special").isEmpty());
    }

    @Test
    void rejectsMalformedIds() throws Exception {
        String token = signupAndLogin();
        sync(token, List.of("Bad Id"), List.of()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
        sync(token, List.of(), List.of("ghost")).andExpect(status().isBadRequest());
        sync(token, List.of("x".repeat(65)), List.of()).andExpect(status().isBadRequest());
    }

    @Test
    void capsUnlocksPerAccount() throws Exception {
        String token = signupAndLogin();
        List<String> full = IntStream.range(0, BlockUnlockService.MAX_PER_KIND).mapToObj(i -> "b" + i).toList();
        sync(token, full, List.of()).andExpect(status().isOk());
        sync(token, full, List.of()).andExpect(status().isOk());
        sync(token, List.of("one-more"), List.of())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("BLOCK_UNLOCK_LIMIT_EXCEEDED"));
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"base\":[],\"special\":[]}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownApiIsNotFoundAndWrongMethodIsNotAllowed() throws Exception {
        String token = signupAndLogin();
        mvc.perform(post("/api/v1/no-such-api").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
    }

    private ResultActions sync(String token, List<String> base, List<String> special) throws Exception {
        return mvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("base", base, "special", special))));
    }

    private String signupAndLogin() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String loginId = "bu" + suffix;
        String password = "Test1234!" + suffix;
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("loginId", loginId, "password", password, "nickname", "n" + suffix))))
                .andExpect(status().isOk());
        String response = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("loginId", loginId, "password", password))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data").path("accessToken").asText();
    }
}
