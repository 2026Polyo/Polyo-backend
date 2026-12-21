package com.polyo.polyo.game;

import com.polyo.polyo.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/normal-games")
public class NormalGameController {
    /** deck: 기본 블록 id(순서대로), specials: 보관함에서 들고 들어갈 특수블록 id. */
    public record StartRequest(
            @NotNull @Size(min = NormalGames.DECK_SIZE, max = NormalGames.DECK_SIZE)
            List<@NotNull @Size(max = 64) String> deck,
            @Size(max = NormalGames.MAX_SPECIALS) List<@NotNull @Size(max = 64) String> specials) {
        public StartRequest {
            specials = specials == null ? List.of() : specials;
        }
    }

    private final NormalGames games;

    public NormalGameController(NormalGames games) {
        this.games = games;
    }

    @PostMapping
    @Operation(summary = "일반모드 시작", description = "서버가 시드를 발급하고 덱이 계정에 해금된 블록인지 확인한다.")
    public ApiResponse<NormalGames.Started> start(Authentication authentication,
                                                  @Valid @RequestBody StartRequest body) {
        return ApiResponse.success(games.start(Long.parseLong(authentication.getName()), body.deck(), body.specials()));
    }
}
