package com.polyo.polyo.game;

import com.polyo.polyo.common.error.ErrorCode;

public enum NormalGameErrorCode implements ErrorCode {
    NORMAL_GAME_INVALID_DECK(400, "덱 구성이 올바르지 않습니다."),
    NORMAL_GAME_BLOCK_LOCKED(403, "해금되지 않은 블록이 덱에 있습니다.");

    private final int status;
    private final String message;

    NormalGameErrorCode(int status, String message) {
        this.status = status;
        this.message = message;
    }

    @Override
    public String code() {
        return name();
    }

    @Override
    public int status() {
        return status;
    }

    @Override
    public String message() {
        return message;
    }
}
