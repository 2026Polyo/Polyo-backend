package com.polyo.polyo.ranking;

import com.polyo.polyo.common.api.ApiResponse;
import com.polyo.polyo.matchroom.dto.MatchRoomUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/rankings", "/api/v1/ranking"})
public class RankingController {
    private final RankingService rankingService;

    public RankingController(RankingService rankingService) {
        this.rankingService = rankingService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<RankingResponse>> getRanking(
            @RequestParam(name = "type", required = false) String type,
            @RequestParam(name = "mode", required = false) String mode,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal MatchRoomUser user) {
        String requestedType = type == null ? mode : type;
        return ResponseEntity.ok(ApiResponse.success(rankingService.getRanking(requestedType, page, size, user == null ? null : Long.valueOf(user.id()))));
    }

    @GetMapping("/{type}")
    public ResponseEntity<ApiResponse<RankingResponse>> getRankingByPath(
            @org.springframework.web.bind.annotation.PathVariable String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal MatchRoomUser user) {
        return ResponseEntity.ok(ApiResponse.success(rankingService.getRanking(type, page, size, user == null ? null : Long.valueOf(user.id()))));
    }
}
