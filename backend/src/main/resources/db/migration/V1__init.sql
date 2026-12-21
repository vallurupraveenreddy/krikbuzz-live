CREATE TABLE users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(80) NOT NULL,
  email VARCHAR(160) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role VARCHAR(10) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_users_email UNIQUE (email)
);
CREATE TABLE matches (
  id VARCHAR(40) PRIMARY KEY,
  team_a VARCHAR(60) NOT NULL, team_a_short VARCHAR(5) NOT NULL,
  team_b VARCHAR(60) NOT NULL, team_b_short VARCHAR(5) NOT NULL,
  status VARCHAR(20) NOT NULL,
  status_text VARCHAR(160) NOT NULL DEFAULT 'Live',
  current_innings INT NOT NULL DEFAULT 1,
  upcoming_over INT NOT NULL DEFAULT 0,
  target_runs INT NULL,
  last_seq BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE balls (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  match_id VARCHAR(40) NOT NULL,
  seq BIGINT NOT NULL,
  innings_no INT NOT NULL,
  over_no INT NOT NULL,
  ball_no INT NOT NULL,
  is_legal BOOLEAN NOT NULL,
  striker VARCHAR(60) NOT NULL, non_striker VARCHAR(60) NOT NULL, bowler VARCHAR(60) NOT NULL,
  cur_striker VARCHAR(60) NOT NULL, cur_non_striker VARCHAR(60) NOT NULL,
  runs_bat INT NOT NULL, extra_type VARCHAR(10) NOT NULL, extra_runs INT NOT NULL,
  delta INT NOT NULL,
  is_wicket BOOLEAN NOT NULL, dismissed VARCHAR(60) NULL,
  total_runs INT NOT NULL, total_wickets INT NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uq_balls_match_seq UNIQUE (match_id, seq),
  CONSTRAINT fk_balls_match FOREIGN KEY (match_id) REFERENCES matches(id)
);
CREATE INDEX idx_balls_over ON balls (match_id, innings_no, over_no);
CREATE TABLE predictions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  match_id VARCHAR(40) NOT NULL,
  innings_no INT NOT NULL,
  over_no INT NOT NULL,
  bucket VARCHAR(5) NOT NULL,
  points INT NULL, actual_runs INT NULL, scored_at TIMESTAMP NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_prediction UNIQUE (user_id, match_id, innings_no, over_no),
  CONSTRAINT fk_pred_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_pred_match FOREIGN KEY (match_id) REFERENCES matches(id)
);
CREATE INDEX idx_pred_over ON predictions (match_id, innings_no, over_no);
CREATE TABLE chat_messages (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  match_id VARCHAR(40) NOT NULL,
  user_id BIGINT NOT NULL,
  content VARCHAR(300) NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_chat_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_chat_match FOREIGN KEY (match_id) REFERENCES matches(id)
);
CREATE INDEX idx_chat ON chat_messages (match_id, id);
CREATE TABLE ai_commentaries (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  ball_id BIGINT NOT NULL,
  text VARCHAR(400) NOT NULL,
  source VARCHAR(10) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_comm_ball UNIQUE (ball_id),
  CONSTRAINT fk_comm_ball FOREIGN KEY (ball_id) REFERENCES balls(id)
);
CREATE TABLE innings_summaries (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  match_id VARCHAR(40) NOT NULL,
  innings_no INT NOT NULL,
  highlight_1 VARCHAR(400) NOT NULL, highlight_2 VARCHAR(400) NOT NULL, highlight_3 VARCHAR(400) NOT NULL,
  source VARCHAR(10) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_summary UNIQUE (match_id, innings_no),
  CONSTRAINT fk_sum_match FOREIGN KEY (match_id) REFERENCES matches(id)
);
INSERT INTO matches (id, team_a, team_a_short, team_b, team_b_short, status)
VALUES ('demo', 'India', 'IND', 'Australia', 'AUS', 'LIVE');
