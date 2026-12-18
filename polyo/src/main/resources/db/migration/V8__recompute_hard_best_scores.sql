-- 하드모드 최고점은 이전에 클라이언트가 보낸 값을 그대로 저장했으므로 조작된 점수가 섞여 있다.
-- 서버가 배치마다 검증하고 종료까지 확인한 hard_mode_games 기록의 최고점으로 다시 계산한다.
-- 검증 기록이 없는 유저의 하드 최고점은 0이 된다. 일반모드 점수는 건드리지 않는다.
UPDATE user_game_scores AS scores
SET hard_best_score = COALESCE((
    SELECT MAX(games.score)
    FROM hard_mode_games AS games
    WHERE games.user_id = scores.user_id AND games.finished
), 0);

-- 검증된 하드 게임은 있지만 점수 행이 아직 없는 유저도 랭킹에 나오게 한다.
INSERT INTO user_game_scores (user_id, normal_best_score, hard_best_score)
SELECT games.user_id, 0, MAX(games.score)
FROM hard_mode_games AS games
WHERE games.finished
GROUP BY games.user_id
ON CONFLICT (user_id) DO NOTHING;
