package com.polyo.polyo.game;

import com.polyo.polyo.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/normal-games")
public class NormalGameController {
    private final NormalGames games;

    public NormalGameController(NormalGames games) {
        this.games = games;
    }

    @PostMapping
    @Operation(summary = "일반모드 시작", description = "서버가 시드를 발급하고 덱이 계정에 해금된 블록인지 확인한다.")
    public ApiResponse<NormalGames.Started> start(Authentication authentication,
                                                  @Valid @RequestBody Deck body) {
        return ApiResponse.success(games.start(Long.parseLong(authentication.getName()), body));
    }
}
