package com.polyo.polyo.game;

import com.polyo.polyo.auth.User;
import com.polyo.polyo.auth.UserRepository;
import com.polyo.polyo.blockunlock.BlockUnlockService;
import com.polyo.polyo.blockunlock.BlockUnlocksResponse;
import com.polyo.polyo.common.error.ApiException;
import com.polyo.polyo.common.error.CommonErrorCode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeckService {
    private final UserRepository users;
    private final BlockUnlockService unlocks;

    public DeckService(UserRepository users, BlockUnlockService unlocks) {
        this.users = users;
        this.unlocks = unlocks;
    }

    @Transactional(readOnly = true)
    public Deck get(long userId) {
        var user = users.findById(userId).orElseThrow(() -> new ApiException(CommonErrorCode.AUTH_UNAUTHORIZED));
        return equipped(user, unlocks.findUnlocks(userId));
    }

    @Transactional
    public Deck save(long userId, Deck deck, boolean initializeOnly) {
        var user = users.findForDeckUpdate(userId)
                .orElseThrow(() -> new ApiException(CommonErrorCode.AUTH_UNAUTHORIZED));
        var owned = unlocks.findUnlocks(userId);
        // 다른 기기가 먼저 저장했으면 브라우저의 이전 덱으로 덮어쓰지 않는다.
        if (initializeOnly) {
            var current = equipped(user, owned);
            if (!current.deck().isEmpty()) return current;
        }
        deck.validate(owned);
        user.equipDeck(deck.deck(), deck.specials());
        return deck;
    }

    private Deck equipped(User user, BlockUnlocksResponse owned) {
        var deck = new Deck(user.getEquippedBaseBlockList(), user.getEquippedSpecialBlockList());
        // 기존 프로필에는 미완성 덱도 저장될 수 있었다.
        return deck.valid() && deck.available(owned) ? deck : new Deck(List.of(), List.of());
    }
}
