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
        if (mode == GameMode.HARD) {
            // 하드모드 점수는 서버가 배치마다 계산하므로 클라이언트가 보낸 값을 받지 않는다.
            throw new ScoreException("SERVER_RECORDED_GAME_MODE", "하드모드 점수는 서버가 기록합니다.", 400);
        }

        if (request.completionId() != null) gifts.recordCompletion(userId, request.completionId());
        UserGameScore score = scoreRepository.findByUserId(userId)
                .orElseGet(() -> new UserGameScore(userId));
        score.updateIfHigher(mode, request.score());
        UserGameScore saved = scoreRepository.save(score);
        return new ScoreResponse(request.gameMode().toLowerCase(), saved.bestScore(mode));
    }

    /** 서버가 끝까지 검증한 하드모드 게임의 점수만 이 경로로 들어온다. */
    @Transactional
    public void recordVerifiedHardScore(long userId, int score) {
        scoreRepository.recordHardScore(userId, score);
    }

    @Transactional
    public BestScoresResponse getBestScores(Long userId) {
        UserGameScore score = scoreRepository.findByUserId(userId)
                .orElseGet(() -> scoreRepository.save(new UserGameScore(userId)));
        return new BestScoresResponse(score.getNormalBestScore(), score.getHardBestScore());
    }
}
