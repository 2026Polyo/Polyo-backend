package com.polyo.polyo.game;

import com.polyo.polyo.blockunlock.BlockUnlocksResponse;
import com.polyo.polyo.common.error.ApiException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.List;

/** 게임 시작과 덱 저장에 같은 순서와 해금 규칙을 적용한다. */
public record Deck(
        @NotNull @Size(min = BASE_COUNT, max = BASE_COUNT) List<@NotNull @Size(max = 64) String> deck,
        @Size(max = MAX_SPECIALS) List<@NotNull @Size(max = 64) String> specials) {
    static final int BASE_COUNT = 10;
    static final int MAX_SPECIALS = 2;

    public Deck {
        specials = specials == null ? List.of() : specials;
    }

    boolean valid() {
        return deck.size() == BASE_COUNT && new HashSet<>(deck).size() == deck.size()
                && deck.stream().allMatch(PieceCatalog::isShape)
                && specials.size() <= MAX_SPECIALS && new HashSet<>(specials).size() == specials.size()
                && specials.stream().allMatch(PieceCatalog::isSpecialBlock);
    }

    boolean available(BlockUnlocksResponse owned) {
        return deck.stream().allMatch(id -> PieceCatalog.isDefaultBlock(id) || owned.base().contains(id))
                && owned.special().containsAll(specials);
    }

    void validate(BlockUnlocksResponse owned) {
        if (!valid()) throw new ApiException(NormalGameErrorCode.NORMAL_GAME_INVALID_DECK);
        if (!available(owned)) throw new ApiException(NormalGameErrorCode.NORMAL_GAME_BLOCK_LOCKED);
    }
}
