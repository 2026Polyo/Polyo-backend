-- 서버가 시드를 발급한 일반모드 게임. 이후 단계에서 클라이언트 기록을 이 시작 정보로 다시 실행해 점수를 검증한다.
CREATE TABLE normal_games (
    game_id VARCHAR(36) PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    seed BIGINT NOT NULL CHECK (seed BETWEEN 0 AND 4294967295),
    -- 덱, 들고 들어간 특수블록, 해금된 기본 블록(JSON). 시작 시점의 값을 그대로 보관한다.
    setup TEXT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'STARTED' CHECK (status IN ('STARTED', 'SUBMITTED')),
    started_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX normal_games_user_started ON normal_games (user_id, started_at DESC);
