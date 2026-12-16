package com.polyo.polyo.ranking;

import com.polyo.polyo.auth.User;
import com.polyo.polyo.auth.UserRepository;
import com.polyo.polyo.score.UserGameScoreRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RankingServiceTest {
    private final UserRepository users = mock(UserRepository.class, withSettings().mockMaker("mock-maker-proxy"));
    private final UserGameScoreRepository scores = mock(UserGameScoreRepository.class, withSettings().mockMaker("mock-maker-proxy"));
    private final RankingService service = new RankingService(users, scores);

    @Test
    void returnsPageWithAbsoluteRanksAndOwnRankOutsidePage() {
        User player = User.create("player", "password", "player");
        ReflectionTestUtils.setField(player, "id", 21L);
        ReflectionTestUtils.setField(player, "trophy", 50);
        var pageable = PageRequest.of(1, 20);
        when(users.findAllByOrderByTrophyDescIdAsc(pageable)).thenReturn(new PageImpl<>(List.of(player), pageable, 21));
        User currentUser = User.create("me", "password", "me");
        ReflectionTestUtils.setField(currentUser, "trophy", 30);
        when(users.findById(30L)).thenReturn(Optional.of(currentUser));
        when(users.countAhead(30, 30L)).thenReturn(29L);

        RankingResponse result = service.getRanking("trophy", 1, 20, 30L);

        assertEquals(21, result.rankings().getFirst().rank());
        assertEquals(30, result.myRanking().rank());
        assertEquals(2, result.totalPages());
        assertEquals(21, result.totalElements());
    }

    @Test
    void rejectsInvalidPageAndSize() {
        assertThrows(RankingException.class, () -> service.getRanking("normal", -1, 20, 1L));
        assertThrows(RankingException.class, () -> service.getRanking("normal", 0, 101, 1L));
    }
}
