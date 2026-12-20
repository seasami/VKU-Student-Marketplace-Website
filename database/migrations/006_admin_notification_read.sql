CREATE TABLE IF NOT EXISTS admin_notification_read (
  admin_id BIGINT UNSIGNED NOT NULL,
  event_kind VARCHAR(32) NOT NULL,
  event_id BIGINT UNSIGNED NOT NULL,
  read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (admin_id, event_kind, event_id),
  FOREIGN KEY (admin_id) REFERENCES user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;
