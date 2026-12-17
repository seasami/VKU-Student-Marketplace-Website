USE marketplace;

ALTER TABLE user ADD COLUMN session_version BIGINT NOT NULL DEFAULT 0 AFTER status;

CREATE TRIGGER user_revoke_sessions_on_status_change
BEFORE UPDATE ON user
FOR EACH ROW
SET NEW.session_version = OLD.session_version + (NEW.status <> OLD.status);
