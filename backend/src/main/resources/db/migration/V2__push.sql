
CREATE TABLE push_subscriptions (
    endpoint_hash CHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    endpoint VARCHAR(2048) NOT NULL,
    p256dh VARCHAR(128) NOT NULL,
    auth_key VARCHAR(64) NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE push_deliveries (
    endpoint_hash CHAR(64) NOT NULL,
    match_id VARCHAR(40) NOT NULL,
    seq BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (endpoint_hash, match_id, seq)
);
