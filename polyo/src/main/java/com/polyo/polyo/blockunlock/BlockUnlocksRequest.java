package com.polyo.polyo.blockunlock;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Blocks the client has unlocked locally. The server keeps the union of everything ever sent.
 * Ids are only checked for shape: the block catalog lives in the frontend.
 */
public record BlockUnlocksRequest(
        @Size(max = BlockUnlockService.MAX_PER_KIND)
        List<@NotNull @Size(max = 64) @Pattern(regexp = BASE_ID) String> base,
        @Size(max = BlockUnlockService.MAX_PER_KIND)
        List<@NotNull @Size(max = 64) @Pattern(regexp = SPECIAL_ID) String> special) {

    /** e.g. {@code tetromino-t-down}. */
    static final String BASE_ID = "[a-z0-9]+(-[a-z0-9]+)*";
    /** A special type prefixed to a base id, e.g. {@code ghost-tetromino-t-down}. */
    static final String SPECIAL_ID = "[a-z0-9]+(-[a-z0-9]+)+";

    public BlockUnlocksRequest {
        base = base == null ? List.of() : base;
        special = special == null ? List.of() : special;
    }
}
