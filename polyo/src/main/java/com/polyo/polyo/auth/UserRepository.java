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
    Page<User> findAllByOrderByTrophyDescIdAsc(Pageable pageable);

    @Query("select count(u) from User u where u.trophy > :score or (u.trophy = :score and u.id < :id)")
    long countAhead(int score, Long id);
}
