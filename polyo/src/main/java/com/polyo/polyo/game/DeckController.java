package com.polyo.polyo.game;

import com.polyo.polyo.common.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/deck")
public class DeckController {
    private final DeckService decks;

    public DeckController(DeckService decks) {
        this.decks = decks;
    }

    @GetMapping
    public ApiResponse<Deck> get(Authentication authentication) {
        return ApiResponse.success(decks.get(Long.parseLong(authentication.getName())));
    }

    @PutMapping
    public ApiResponse<Deck> save(Authentication authentication, @Valid @RequestBody Deck deck,
                                  @RequestParam(defaultValue = "false") boolean initializeOnly) {
        return ApiResponse.success(decks.save(Long.parseLong(authentication.getName()), deck, initializeOnly));
    }
}
