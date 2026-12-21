-- Stop application writes and back up first. MySQL DDL commits implicitly.
-- Financial approvals and penalty revocations must belong to administrators.
CREATE TABLE moderator (
  user_id BIGINT UNSIGNED NOT NULL,
  profile_role ENUM('STUDENT','ADMIN','MODERATOR') NOT NULL DEFAULT 'MODERATOR',
  fullname VARCHAR(160) NULL,
  gender ENUM('MALE','FEMALE','OTHER') NULL,
  dob DATE NULL,
  moderator_code VARCHAR(40) NULL,
  department VARCHAR(120) NULL,
  phone VARCHAR(10) NULL,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_moderator_code (moderator_code),
  UNIQUE KEY uq_moderator_phone (phone),
  CONSTRAINT chk_moderator_role CHECK (profile_role='MODERATOR'),
  CONSTRAINT fk_moderator_user FOREIGN KEY (user_id,profile_role) REFERENCES user(user_id,role) ON DELETE CASCADE
) ENGINE=InnoDB;

ALTER TABLE report DROP FOREIGN KEY fk_report_handler,
  ADD CONSTRAINT fk_report_handler_user FOREIGN KEY (handled_by) REFERENCES user(user_id) ON DELETE SET NULL;
ALTER TABLE support_ticket DROP FOREIGN KEY fk_support_ticket_admin,
  ADD CONSTRAINT fk_support_ticket_admin_user FOREIGN KEY (assigned_admin_id) REFERENCES user(user_id) ON DELETE SET NULL;
ALTER TABLE order_dispute DROP FOREIGN KEY fk_dispute_investigator,
  ADD CONSTRAINT fk_dispute_investigator_user FOREIGN KEY (investigator_id) REFERENCES user(user_id);

START TRANSACTION;
INSERT INTO moderator(user_id,fullname,gender,dob,moderator_code,department,phone)
SELECT u.user_id,a.fullname,a.gender,a.dob,a.admin_code,a.department,a.phone
FROM user u LEFT JOIN admin a USING(user_id) WHERE u.role='MODERATOR';

-- Keep unexpected financial or revocation references intact. The role constraint
-- below will stop the upgrade if these legacy inconsistencies need review.
DELETE a FROM admin a JOIN moderator m USING(user_id)
WHERE NOT EXISTS (SELECT 1 FROM withdrawal_request w WHERE w.processed_by=a.user_id)
  AND NOT EXISTS (SELECT 1 FROM moderation_penalty p WHERE p.revoked_by=a.user_id);
COMMIT;

ALTER TABLE admin DROP FOREIGN KEY fk_admin_user,
  ADD COLUMN profile_role ENUM('STUDENT','ADMIN','MODERATOR') NOT NULL DEFAULT 'ADMIN',
  ADD CONSTRAINT chk_admin_role CHECK (profile_role='ADMIN'),
  ADD CONSTRAINT fk_admin_profile_user FOREIGN KEY (user_id,profile_role) REFERENCES user(user_id,role) ON DELETE CASCADE;
