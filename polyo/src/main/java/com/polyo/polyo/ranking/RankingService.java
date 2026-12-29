package com.polyo.polyo.ranking;

import com.polyo.polyo.auth.UserRepository;
import com.polyo.polyo.score.UserGameScoreRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RankingService {
    private final UserRepository userRepository;
    private final UserGameScoreRepository scoreRepository;

    public RankingService(UserRepository userRepository, UserGameScoreRepository scoreRepository) {
        this.userRepository = userRepository;
        this.scoreRepository = scoreRepository;
    }

    @Transactional(readOnly = true)
    public RankingResponse getRanking(String type, int page, int size, Long userId) {
        RankingType rankingType;
        try {
            rankingType = RankingType.from(type);
        } catch (IllegalArgumentException exception) {
            throw new RankingException("INVALID_RANKING_TYPE", exception.getMessage(), 400);
        }
        if (page < 0 || size < 1 || size > 100 || ((long) page + 1) * size > Integer.MAX_VALUE) {
            throw new RankingException("INVALID_PAGINATION", "유효하지 않은 페이지 또는 페이지 크기입니다.", 400);
        }
        var pageable = PageRequest.of(page, size);
        Page<RankingEntry> entries = switch (rankingType) {
            case TROPHY -> userRepository.findRankedByTrophy(pageable)
                    .map(user -> new RankingEntry(0, String.valueOf(user.getId()), user.getNickname(), user.getTrophy()));
            case NORMAL -> scoreRepository.findRankedByNormalScore(pageable)
                    .map(score -> new RankingEntry(0, String.valueOf(score.getUserId()), score.getUser().getNickname(), score.getNormalBestScore()));
            case HARD -> scoreRepository.findRankedByHardScore(pageable)
                    .map(score -> new RankingEntry(0, String.valueOf(score.getUserId()), score.getUser().getNickname(), score.getHardBestScore()));
        };
        List<RankingEntry> ranked = new ArrayList<>();
        for (int i = 0; i < entries.getNumberOfElements(); i++) {
            RankingEntry entry = entries.getContent().get(i);
            ranked.add(new RankingEntry(Math.toIntExact(entries.getPageable().getOffset() + i + 1), entry.userId(), entry.nickname(), entry.score()));
        }
        RankingEntry myRanking = null;
        if (userId != null) {
            if (rankingType == RankingType.TROPHY) {
                myRanking = userRepository.findById(userId).filter(user -> user.getTrophy() > 0).map(user -> new RankingEntry(
                        Math.toIntExact(userRepository.countAhead(user.getTrophy(), userId) + 1),
                        String.valueOf(userId), user.getNickname(), user.getTrophy())).orElse(null);
            } else {
                myRanking = scoreRepository.findByUserId(userId).map(score -> {
                    int value = rankingType == RankingType.NORMAL ? score.getNormalBestScore() : score.getHardBestScore();
                    if (value == 0) {
                        return null;
                    }
                    long ahead = rankingType == RankingType.NORMAL ? scoreRepository.countAheadByNormalScore(value, userId)
                            : scoreRepository.countAheadByHardScore(value, userId);
                    return new RankingEntry(Math.toIntExact(ahead + 1), String.valueOf(userId), score.getUser().getNickname(), value);
                }).orElse(null);
            }
        }
        return new RankingResponse(rankingType.name().toLowerCase(), ranked, page, size,
                entries.getTotalElements(), entries.getTotalPages(), myRanking);
    }
}
