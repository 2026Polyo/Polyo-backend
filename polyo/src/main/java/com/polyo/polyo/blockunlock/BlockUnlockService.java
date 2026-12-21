package com.polyo.polyo.blockunlock;

import com.polyo.polyo.blockunlock.BlockUnlockRepository.Kind;
import com.polyo.polyo.common.error.ApiException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BlockUnlockService {
    /** Upper bound per kind and account, so one account cannot grow the table without limit. */
    static final int MAX_PER_KIND = 500;

    private final BlockUnlockRepository repository;

    public BlockUnlockService(BlockUnlockRepository repository) {
        this.repository = repository;
    }

    /** Adds the client's unlocks to the account and returns everything the account has unlocked. */
    @Transactional
    public BlockUnlocksResponse sync(long userId, BlockUnlocksRequest request) {
        repository.lockUser(userId);
        return new BlockUnlocksResponse(
                merge(userId, Kind.BASE, request.base()),
                merge(userId, Kind.SPECIAL, request.special()));
    }

    /** 계정에 저장된 해금 목록. 게임 시작 정보를 검증할 때 쓴다. */
    @Transactional(readOnly = true)
    public BlockUnlocksResponse findUnlocks(long userId) {
        return new BlockUnlocksResponse(
                repository.findBlockIds(userId, Kind.BASE),
                repository.findBlockIds(userId, Kind.SPECIAL));
    }

    private List<String> merge(long userId, Kind kind, List<String> sent) {
        List<String> stored = repository.findBlockIds(userId, kind);
        Set<String> added = new LinkedHashSet<>(sent);
        stored.forEach(added::remove);
        if (added.isEmpty()) {
            return stored;
        }
        if (stored.size() + added.size() > MAX_PER_KIND) {
            throw new ApiException(BlockUnlockErrorCode.BLOCK_UNLOCK_LIMIT_EXCEEDED);
        }
        repository.insertAll(userId, kind, added);
        List<String> merged = new ArrayList<>(stored);
        merged.addAll(added);
        return merged;
    }
}
