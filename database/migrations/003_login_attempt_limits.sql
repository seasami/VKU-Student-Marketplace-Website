CREATE TABLE login_attempt (
  attempt_key VARCHAR(80) CHARACTER SET ascii PRIMARY KEY,
  started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  failures INT UNSIGNED NOT NULL DEFAULT 0,
  blocked_until DATETIME NULL,
  INDEX idx_attempt_started (started_at)
) ENGINE=InnoDB;
