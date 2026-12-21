package com.polyo.polyo.blockunlock;

import com.polyo.polyo.common.error.ErrorCode;

public enum BlockUnlockErrorCode implements ErrorCode {
    BLOCK_UNLOCK_LIMIT_EXCEEDED(400, "해금할 수 있는 블록 수를 초과했습니다.");

    private final int status;
    private final String message;

    BlockUnlockErrorCode(int status, String message) {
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
