INSERT INTO shop_themes (theme_id, name, price) VALUES ('theme_christmas', '크리스마스', 0);

CREATE TABLE christmas_completions (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    completion_id UUID NOT NULL,
    PRIMARY KEY (user_id, completion_id)
);
