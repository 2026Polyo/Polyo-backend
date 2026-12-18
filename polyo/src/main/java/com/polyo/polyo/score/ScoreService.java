package com.polyo.polyo.score;

import com.polyo.polyo.shop.service.ChristmasGiftService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScoreService {
    private final UserGameScoreRepository scoreRepository;

    private final ChristmasGiftService gifts;

    public ScoreService(UserGameScoreRepository scoreRepository, ChristmasGiftService gifts) {
        this.gifts = gifts;
        this.scoreRepository = scoreRepository;
    }

    @Transactional
    public ScoreResponse saveBestScore(Long userId, SaveScoreRequest request) {
        GameMode mode;
        try {
            mode = GameMode.from(request.gameMode());
        } catch (IllegalArgumentException exception) {
            throw new ScoreException("INVALID_GAME_MODE", exception.getMessage(), 400);
        }

        if (request.completionId() != null) gifts.recordCompletion(userId, request.completionId());
        UserGameScore score = scoreRepository.findByUserId(userId)
                .orElseGet(() -> new UserGameScore(userId));
        score.updateIfHigher(mode, request.score());
        UserGameScore saved = scoreRepository.save(score);
        return new ScoreResponse(request.gameMode().toLowerCase(), saved.bestScore(mode));
    }

    @Transactional
    public BestScoresResponse getBestScores(Long userId) {
        UserGameScore score = scoreRepository.findByUserId(userId)
                .orElseGet(() -> scoreRepository.save(new UserGameScore(userId)));
        return new BestScoresResponse(score.getNormalBestScore(), score.getHardBestScore());
    }
}
