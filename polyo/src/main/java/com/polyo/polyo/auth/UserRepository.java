package com.polyo.polyo.auth;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByLoginId(String loginId);
    boolean existsByNickname(String nickname);
    Optional<User> findByLoginId(String loginId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findForDeckUpdate(long id);
    List<User> findAllByOrderByTrophyDescIdAsc();

    /** 트로피를 한 번도 얻지 못한 사용자(0개)는 랭킹에서 뺀다. */
    @Query("select u from User u where u.trophy > 0 order by u.trophy desc, u.id asc")
    Page<User> findRankedByTrophy(Pageable pageable);

    @Query("select count(u) from User u where u.trophy > :score or (u.trophy = :score and u.id < :id)")
    long countAhead(int score, Long id);
}
