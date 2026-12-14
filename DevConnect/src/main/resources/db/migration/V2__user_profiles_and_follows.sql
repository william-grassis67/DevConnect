ALTER TABLE users ADD COLUMN bio VARCHAR(500) NULL;
ALTER TABLE users ADD COLUMN avatar_key VARCHAR(64) NULL;

CREATE INDEX idx_users_display_name ON users (nome);

CREATE TABLE user_follows (
    id BIGINT NOT NULL AUTO_INCREMENT,
    follower_id BIGINT NOT NULL,
    following_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_user_follows PRIMARY KEY (id),
    CONSTRAINT uk_user_follows_follower_following UNIQUE (follower_id, following_id),
    CONSTRAINT fk_user_follows_follower FOREIGN KEY (follower_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_follows_following FOREIGN KEY (following_id)
        REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_user_follows_follower (follower_id),
    INDEX idx_user_follows_following (following_id)
);
