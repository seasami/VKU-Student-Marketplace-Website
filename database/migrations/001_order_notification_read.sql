USE marketplace;

CREATE TABLE IF NOT EXISTS order_notification_read (
  history_id BIGINT UNSIGNED NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (history_id,user_id),
  CONSTRAINT fk_order_notification_history FOREIGN KEY (history_id) REFERENCES order_status_history(history_id) ON DELETE CASCADE,
  CONSTRAINT fk_order_notification_reader FOREIGN KEY (user_id) REFERENCES user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;
