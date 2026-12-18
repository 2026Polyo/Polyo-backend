package com.polyo.polyo.blockunlock;

import com.polyo.polyo.common.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/block-unlocks")
public class BlockUnlockController {
    private final BlockUnlockService blockUnlockService;

    public BlockUnlockController(BlockUnlockService blockUnlockService) {
        this.blockUnlockService = blockUnlockService;
    }

    /** Stores the sent unlocks for the logged-in account and returns all of its unlocks. */
    @PostMapping
    public ResponseEntity<ApiResponse<BlockUnlocksResponse>> sync(
            Authentication authentication, @Valid @RequestBody BlockUnlocksRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                blockUnlockService.sync(Long.parseLong(authentication.getName()), request)));
    }
}
