ALTER TABLE user MODIFY role ENUM('STUDENT','ADMIN','MODERATOR') NOT NULL DEFAULT 'STUDENT';
ALTER TABLE report MODIFY status ENUM('PENDING','IN_PROGRESS','RESOLVED','DISMISSED','ESCALATED') NOT NULL DEFAULT 'PENDING',
  ADD COLUMN assigned_at DATETIME NULL;
ALTER TABLE support_ticket ADD COLUMN assigned_at DATETIME NULL;
ALTER TABLE review ADD COLUMN hidden BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE product ADD COLUMN moderation_hold BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE order_dispute
  ADD COLUMN investigator_id BIGINT UNSIGNED NULL,
  ADD COLUMN assigned_at DATETIME NULL,
  ADD COLUMN recommendation TEXT NULL,
  ADD COLUMN evidence_request TEXT NULL,
  ADD COLUMN awaiting_evidence BOOLEAN NOT NULL DEFAULT FALSE,
  ADD CONSTRAINT fk_dispute_investigator FOREIGN KEY (investigator_id) REFERENCES admin(user_id);

CREATE TABLE moderation_penalty (
  audit_id BIGINT UNSIGNED PRIMARY KEY,
  student_id BIGINT UNSIGNED NOT NULL,
  action_type ENUM('REMIND','WARN','LOCK','HIDE_PRODUCT','HIDE_REVIEW') NOT NULL,
  target_id BIGINT UNSIGNED NOT NULL,
  expires_at DATETIME NULL,
  revoked_by BIGINT UNSIGNED NULL,
  revoked_at DATETIME NULL,
  revoke_reason VARCHAR(500) NULL,
  INDEX idx_penalty_student(student_id,audit_id),
  FOREIGN KEY (audit_id) REFERENCES admin_audit(audit_id),
  FOREIGN KEY (revoked_by) REFERENCES admin(user_id)
) ENGINE=InnoDB;
