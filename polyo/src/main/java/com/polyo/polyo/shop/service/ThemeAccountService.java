package com.polyo.polyo.shop.service;

import com.polyo.polyo.credit.service.CoinWallet;
import com.polyo.polyo.shop.dto.ThemeAccount;
import com.polyo.polyo.shop.repository.ThemeShopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ThemeAccountService {
    private final ThemeShopRepository themes;
    private final CoinWallet wallet;

    private final ChristmasGiftService gifts;

    public ThemeAccountService(ChristmasGiftService gifts, ThemeShopRepository themes, CoinWallet wallet) {
        this.gifts = gifts;
        this.themes = themes;
        this.wallet = wallet;
    }

    @Transactional(readOnly = true)
    public ThemeAccount get(long userId) {
        return account(userId, wallet.balance(userId));
    }

    public ThemeAccount account(long userId, int coin) {
        var owned = themes.findOwnedThemeIds(userId);
        boolean ready = !owned.contains(ChristmasGiftService.THEME) && gifts.eligible(userId);
        return new ThemeAccount(coin, owned, themes.equippedThemeId(userId), ready);
    }

    @Transactional(readOnly = true)
    public String equippedThemeId(long userId) {
        return themes.equippedThemeId(userId);
    }
}
