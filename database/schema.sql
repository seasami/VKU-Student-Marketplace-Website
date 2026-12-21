CREATE DATABASE IF NOT EXISTS marketplace
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE marketplace;

CREATE TABLE user (
  user_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  username VARCHAR(100) NOT NULL UNIQUE,
  email VARCHAR(254) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  google_sub VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NULL UNIQUE,
  username_changed_at DATETIME NULL,
  locked_until DATETIME NULL,
  INDEX idx_unlock(status,locked_until),
  role ENUM('STUDENT','ADMIN','MODERATOR') NOT NULL DEFAULT 'STUDENT',
  status ENUM('ACTIVE','LOCKED','DISABLED') NOT NULL DEFAULT 'ACTIVE',
  session_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_user_email (email),
  UNIQUE KEY uq_user_id_role (user_id,role),
  KEY idx_user_role_status (role,status)
) ENGINE=InnoDB;

CREATE TRIGGER user_revoke_sessions_on_status_change
BEFORE UPDATE ON user
FOR EACH ROW
SET NEW.session_version = OLD.session_version + (NEW.status <> OLD.status);

CREATE TABLE user_avatar (
  user_id BIGINT UNSIGNED NOT NULL,
  image_data MEDIUMBLOB NOT NULL,
  PRIMARY KEY (user_id),
  CONSTRAINT fk_user_avatar_user FOREIGN KEY (user_id) REFERENCES user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE student (
  user_id BIGINT UNSIGNED NOT NULL,
  fullname VARCHAR(160) NULL DEFAULT NULL,
  gender ENUM('MALE','FEMALE','OTHER') NULL DEFAULT 'MALE',
  dob DATE NULL DEFAULT NULL,
  student_code VARCHAR(10) NULL DEFAULT NULL ,
  faculty VARCHAR(120) NULL DEFAULT NULL,
  major VARCHAR(120) NULL DEFAULT NULL,
  phone VARCHAR(10) UNIQUE NULL DEFAULT NULL,
  bio VARCHAR(500) NULL,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_student_code (student_code),
  CONSTRAINT fk_student_user FOREIGN KEY (user_id) REFERENCES user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE `admin` (
  user_id BIGINT UNSIGNED NOT NULL,
  fullname VARCHAR(160) NULL DEFAULT NULL,
  gender ENUM('MALE','FEMALE','OTHER') NULL DEFAULT 'MALE',
  dob DATE NULL DEFAULT NULL,
  profile_role ENUM('STUDENT','ADMIN','MODERATOR') NOT NULL DEFAULT 'ADMIN',
  admin_code VARCHAR(40) NULL DEFAULT NULL,
  department VARCHAR(120) NULL DEFAULT NULL,
  phone VARCHAR(10) UNIQUE NULL DEFAULT NULL,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_admin_code (admin_code),
  CONSTRAINT chk_admin_role CHECK (profile_role='ADMIN'),
  CONSTRAINT fk_admin_profile_user FOREIGN KEY (user_id,profile_role) REFERENCES user(user_id,role) ON DELETE CASCADE
) ENGINE=InnoDB;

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

CREATE TABLE category (
  category_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  parent_id BIGINT UNSIGNED NULL,
  category_name VARCHAR(100) NOT NULL,
  parent_key BIGINT UNSIGNED GENERATED ALWAYS AS (IFNULL(parent_id, 0)) STORED,
  description VARCHAR(500) NULL,
  status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (category_id),
  UNIQUE KEY uq_category_category_name_parent (category_name,parent_key),
  CONSTRAINT fk_category_parent FOREIGN KEY (parent_id) REFERENCES category(category_id) ON DELETE RESTRICT
) ENGINE=InnoDB;

DELIMITER //
CREATE TRIGGER trg_category_before_insert
BEFORE INSERT ON category
FOR EACH ROW
BEGIN
  IF NEW.parent_id IS NOT NULL AND NEW.parent_id = NEW.category_id THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A category cannot be its own parent';
  END IF;
END//

CREATE TRIGGER trg_category_before_update
BEFORE UPDATE ON category
FOR EACH ROW
BEGIN
  DECLARE cycle_found BOOLEAN DEFAULT FALSE;

  IF NEW.parent_id IS NOT NULL THEN
    IF NEW.parent_id = NEW.category_id THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A category cannot be its own parent';
    END IF;

    WITH RECURSIVE category_ancestors (category_id, parent_id) AS (
      SELECT category_id, parent_id
      FROM category
      WHERE category_id = NEW.parent_id
      UNION DISTINCT
      SELECT c.category_id, c.parent_id
      FROM category AS c
      JOIN category_ancestors AS a ON c.category_id = a.parent_id
    )
    SELECT EXISTS (
      SELECT 1
      FROM category_ancestors
      WHERE category_id = NEW.category_id
    ) INTO cycle_found;

    IF cycle_found THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A category cannot be moved below its descendant';
    END IF;
  END IF;
END//
DELIMITER ;

CREATE TABLE product (
  moderation_hold BOOLEAN NOT NULL DEFAULT FALSE,
  product_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  seller_id BIGINT UNSIGNED NOT NULL,
  category_id BIGINT UNSIGNED NOT NULL,
  title VARCHAR(180) NOT NULL,
  description TEXT NOT NULL,
  price DECIMAL(12,2) NOT NULL,
  stock_quantity INT UNSIGNED NOT NULL DEFAULT 0,
  item_condition ENUM('NEW','LIKE_NEW','GOOD','FAIR','FOR_PARTS') NOT NULL,
  status ENUM('DRAFT','ACTIVE','RESERVED','SOLD','HIDDEN','REMOVED') NOT NULL DEFAULT 'DRAFT',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (product_id),
  UNIQUE KEY uq_product_id_seller (product_id,seller_id),
  CONSTRAINT chk_product_price CHECK (price >= 0),
  CONSTRAINT chk_product_stock_quantity CHECK (stock_quantity >= 0),
  CONSTRAINT fk_product_seller FOREIGN KEY (seller_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category(category_id) ON DELETE RESTRICT,
  KEY idx_product_listing (status,category_id,created_at),
  KEY idx_product_seller (seller_id,status),
  FULLTEXT KEY ft_product_search (title,description)
) ENGINE=InnoDB;

CREATE TABLE product_detail (
  product_id BIGINT UNSIGNED NOT NULL,
  brand VARCHAR(120) NULL,
  model VARCHAR(120) NULL,
  specifications JSON NULL,
  condition_notes VARCHAR(1000) NULL,
  purchase_year YEAR NULL,
  meetup_area VARCHAR(180) NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (product_id),
  CONSTRAINT fk_product_detail_product FOREIGN KEY (product_id) REFERENCES product(product_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE product_image (
  image_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  storage_path VARCHAR(500) NOT NULL,
  alt_text VARCHAR(180) NULL,
  sort_order SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (image_id),
  CONSTRAINT fk_product_image_product FOREIGN KEY (product_id) REFERENCES product(product_id) ON DELETE CASCADE,
  KEY idx_product_image_sort (product_id,sort_order)
) ENGINE=InnoDB;

CREATE TABLE favorite (
  user_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id,product_id),
  CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES user(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_favorite_product FOREIGN KEY (product_id) REFERENCES product(product_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE cart_item (
  buyer_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  quantity INT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (buyer_id,product_id),
  CONSTRAINT chk_cart_item_quantity CHECK (quantity > 0),
  CONSTRAINT fk_cart_item_buyer FOREIGN KEY (buyer_id) REFERENCES user(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_cart_item_product FOREIGN KEY (product_id) REFERENCES product(product_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE market_order (
  order_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  buyer_id BIGINT UNSIGNED NOT NULL,
  seller_id BIGINT UNSIGNED NOT NULL,
  status ENUM('PENDING_SELLER','REJECTED','PENDING_PAYMENT','PAID_BANK_TRANSFER','PAID_COD','AWAITING_CONFIRMATION','COMPLETED','CANCELLED','DISPUTED','EXPIRED') NOT NULL DEFAULT 'PENDING_SELLER',
  payment_method ENUM('BANK_TRANSFER','COD') NOT NULL,
  quantity INT UNSIGNED NOT NULL DEFAULT 1,
  unit_price DECIMAL(12,2) NOT NULL,
  item_amount DECIMAL(12,2) NOT NULL,
  stock_reserved_on_accept BOOLEAN NOT NULL DEFAULT FALSE,
  accepted_at DATETIME NULL,
  payment_due_at DATETIME NULL,
  INDEX idx_order_created(created_at),
  INDEX idx_order_completed(completed_at),
  INDEX idx_order_due (status, payment_due_at, order_id),
  paid_at DATETIME NULL,
  buyer_confirmed_at DATETIME NULL,
  seller_confirmed_at DATETIME NULL,
  completed_at DATETIME NULL,
  cancelled_at DATETIME NULL,
  cancel_reason VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (order_id),
  UNIQUE KEY uq_market_order_product_parties (order_id,product_id,buyer_id,seller_id),
  UNIQUE KEY uq_market_order_id_parties (order_id,buyer_id,seller_id),
  UNIQUE KEY uq_market_order_id_seller (order_id,seller_id),
  UNIQUE KEY uq_market_order_id_amount (order_id,item_amount),
  CONSTRAINT chk_market_order_quantity CHECK (quantity > 0),
  CONSTRAINT chk_market_order_unit_price CHECK (unit_price >= 0),
  CONSTRAINT chk_market_order_amount CHECK (item_amount >= 0 AND item_amount = unit_price * quantity),
  CONSTRAINT chk_market_order_parties CHECK (buyer_id <> seller_id),
  CONSTRAINT chk_market_order_payment_method CHECK (
    (status <> 'PAID_BANK_TRANSFER' OR payment_method = 'BANK_TRANSFER')
    AND (status <> 'PAID_COD' OR payment_method = 'COD')
  ),
  completed_by_admin BIGINT UNSIGNED NULL,
  CONSTRAINT chk_order_completed CHECK (
    status <> 'COMPLETED'
    OR (
      (completed_by_admin IS NOT NULL OR (buyer_confirmed_at IS NOT NULL AND seller_confirmed_at IS NOT NULL))
      AND completed_at IS NOT NULL
    )
  ),
  CONSTRAINT fk_market_order_product_seller FOREIGN KEY (product_id,seller_id) REFERENCES product(product_id,seller_id) ON DELETE RESTRICT,
  CONSTRAINT fk_market_order_buyer FOREIGN KEY (buyer_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_market_order_seller FOREIGN KEY (seller_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  KEY idx_market_order_buyer (buyer_id,status,created_at),
  KEY idx_market_order_seller (seller_id,status,created_at),
  KEY idx_market_order_product (product_id,status)
) ENGINE=InnoDB;

CREATE TABLE conversation (
  conversation_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  buyer_id BIGINT UNSIGNED NOT NULL,
  seller_id BIGINT UNSIGNED NOT NULL,
  order_id BIGINT UNSIGNED NULL,
  status ENUM('OPEN','CLOSED','BLOCKED') NOT NULL DEFAULT 'OPEN',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (conversation_id),
  UNIQUE KEY uq_conversation_product_buyer_seller (product_id,buyer_id,seller_id),
  UNIQUE KEY uq_conversation_id_parties (conversation_id,buyer_id,seller_id),
  CONSTRAINT chk_conversation_parties CHECK (buyer_id <> seller_id),
  CONSTRAINT fk_conversation_product_seller FOREIGN KEY (product_id,seller_id) REFERENCES product(product_id,seller_id) ON DELETE RESTRICT,
  CONSTRAINT fk_conversation_buyer FOREIGN KEY (buyer_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_conversation_seller FOREIGN KEY (seller_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_conversation_order FOREIGN KEY (order_id,product_id,buyer_id,seller_id) REFERENCES market_order(order_id,product_id,buyer_id,seller_id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE message (
  message_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  conversation_id BIGINT UNSIGNED NOT NULL,
  buyer_id BIGINT UNSIGNED NOT NULL,
  seller_id BIGINT UNSIGNED NOT NULL,
  sender_id BIGINT UNSIGNED NOT NULL,
  body TEXT NOT NULL,
  image_data MEDIUMBLOB NULL,
  sent_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at DATETIME NULL,
  PRIMARY KEY (message_id),
  CONSTRAINT chk_message_sender_party CHECK (sender_id = buyer_id OR sender_id = seller_id),
  CONSTRAINT fk_message_conversation_parties FOREIGN KEY (conversation_id,buyer_id,seller_id) REFERENCES conversation(conversation_id,buyer_id,seller_id) ON DELETE CASCADE,
  CONSTRAINT fk_message_sender FOREIGN KEY (sender_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  KEY idx_message_conversation_time (conversation_id,sent_at)
) ENGINE=InnoDB;

CREATE TABLE order_status_history (
  history_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  changed_by BIGINT UNSIGNED NULL,
  old_status VARCHAR(40) NULL,
  new_status VARCHAR(40) NOT NULL,
  note VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (history_id),
  CONSTRAINT fk_order_status_history_order FOREIGN KEY (order_id) REFERENCES market_order(order_id) ON DELETE CASCADE,
  CONSTRAINT fk_order_status_history_user FOREIGN KEY (changed_by) REFERENCES user(user_id) ON DELETE SET NULL,
  KEY idx_order_status_history_time (order_id,created_at)
) ENGINE=InnoDB;

CREATE TABLE order_notification_read (
  history_id BIGINT UNSIGNED NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (history_id,user_id),
  CONSTRAINT fk_order_notification_history FOREIGN KEY (history_id) REFERENCES order_status_history(history_id) ON DELETE CASCADE,
  CONSTRAINT fk_order_notification_reader FOREIGN KEY (user_id) REFERENCES user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE platform_fee_rule (
  fee_rule_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  fee_rate DECIMAL(7,6) NOT NULL,
  effective_from DATETIME NOT NULL,
  effective_to DATETIME NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (fee_rule_id),
  CONSTRAINT chk_platform_fee_rate CHECK (fee_rate >= 0 AND fee_rate <= 1),
  KEY idx_platform_fee_rule_dates (is_active,effective_from,effective_to)
) ENGINE=InnoDB;

CREATE TABLE payment_code (
  payment_code_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  code_hash CHAR(64) NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  status ENUM('PENDING','USED','EXPIRED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  expires_at DATETIME NOT NULL,
  used_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (payment_code_id),
  UNIQUE KEY uq_payment_code_hash (code_hash),
  UNIQUE KEY uq_payment_code_order_amount (payment_code_id,order_id,amount),
  CONSTRAINT chk_payment_code_amount CHECK (amount >= 0),
  CONSTRAINT fk_payment_code_order_amount FOREIGN KEY (order_id,amount) REFERENCES market_order(order_id,item_amount) ON DELETE RESTRICT,
  KEY idx_payment_code_order_status (order_id,status)
) ENGINE=InnoDB;

CREATE TABLE payment_detail (
  payment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  payment_code_id BIGINT UNSIGNED NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  fee_rule_id BIGINT UNSIGNED NULL,
  fee_rate_snapshot DECIMAL(7,6) NOT NULL DEFAULT 0,
  fee_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
  seller_net_amount DECIMAL(12,2) NOT NULL,
  status ENUM('PAID','REFUNDED') NOT NULL DEFAULT 'PAID',
  confirmed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (payment_id),
  UNIQUE KEY uq_payment_detail_order (order_id),
  UNIQUE KEY uq_payment_detail_code (payment_code_id),
  CONSTRAINT chk_payment_detail_amounts CHECK (
    amount >= 0
    AND fee_amount >= 0
    AND fee_amount <= amount
    AND seller_net_amount = amount - fee_amount
    AND fee_amount = ROUND(amount * fee_rate_snapshot,2)
  ),
  CONSTRAINT chk_payment_detail_fee_rate CHECK (fee_rate_snapshot >= 0 AND fee_rate_snapshot <= 1),
  CONSTRAINT fk_payment_detail_order FOREIGN KEY (order_id) REFERENCES market_order(order_id) ON DELETE RESTRICT,
  CONSTRAINT fk_payment_detail_code_order_amount FOREIGN KEY (payment_code_id,order_id,amount) REFERENCES payment_code(payment_code_id,order_id,amount) ON DELETE RESTRICT,
  CONSTRAINT fk_payment_detail_fee_rule FOREIGN KEY (fee_rule_id) REFERENCES platform_fee_rule(fee_rule_id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE withdrawal_request (
  withdrawal_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  seller_id BIGINT UNSIGNED NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  status ENUM('PENDING','APPROVED','REJECTED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  requested_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  processed_at DATETIME NULL,
  processed_by BIGINT UNSIGNED NULL,
  seller_note VARCHAR(500) NULL,
  admin_note VARCHAR(500) NULL,
  PRIMARY KEY (withdrawal_id),
  UNIQUE KEY uq_withdrawal_id_seller (withdrawal_id,seller_id),
  CONSTRAINT chk_withdrawal_amount CHECK (amount > 0),
  CONSTRAINT fk_withdrawal_seller FOREIGN KEY (seller_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_withdrawal_admin FOREIGN KEY (processed_by) REFERENCES `admin`(user_id) ON DELETE SET NULL,
  KEY idx_withdrawal_seller_status (seller_id,status,requested_at)
) ENGINE=InnoDB;

CREATE TABLE wallet_transaction (
  wallet_transaction_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  seller_id BIGINT UNSIGNED NOT NULL,
  order_id BIGINT UNSIGNED NULL,
  withdrawal_id BIGINT UNSIGNED NULL,
  transaction_type ENUM('SALE_CREDIT','WITHDRAWAL_HOLD','WITHDRAWAL_RELEASE','WITHDRAWAL_PAID','REFUND_DEBIT','ADJUSTMENT') NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  note VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (wallet_transaction_id),
  CONSTRAINT chk_wallet_transaction_amount CHECK (amount > 0),
  CONSTRAINT chk_wallet_transaction_reference CHECK (
    (transaction_type IN ('SALE_CREDIT','REFUND_DEBIT') AND order_id IS NOT NULL AND withdrawal_id IS NULL)
    OR (transaction_type IN ('WITHDRAWAL_HOLD','WITHDRAWAL_RELEASE','WITHDRAWAL_PAID') AND order_id IS NULL AND withdrawal_id IS NOT NULL)
    OR (transaction_type = 'ADJUSTMENT' AND order_id IS NULL AND withdrawal_id IS NULL)
  ),
  CONSTRAINT fk_wallet_transaction_seller FOREIGN KEY (seller_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_wallet_transaction_order_seller FOREIGN KEY (order_id,seller_id) REFERENCES market_order(order_id,seller_id) ON DELETE RESTRICT,
  CONSTRAINT fk_wallet_transaction_withdrawal_seller FOREIGN KEY (withdrawal_id,seller_id) REFERENCES withdrawal_request(withdrawal_id,seller_id) ON DELETE RESTRICT,
  KEY idx_wallet_transaction_seller_time (seller_id,created_at),
  KEY idx_wallet_transaction_order (order_id)
) ENGINE=InnoDB;

CREATE TABLE review (
  hidden BOOLEAN NOT NULL DEFAULT FALSE,
  review_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  buyer_id BIGINT UNSIGNED NOT NULL,
  seller_id BIGINT UNSIGNED NOT NULL,
  reviewer_id BIGINT UNSIGNED NOT NULL,
  reviewee_id BIGINT UNSIGNED NOT NULL,
  rating TINYINT UNSIGNED NOT NULL,
  comment VARCHAR(1000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (review_id),
  UNIQUE KEY uq_review_order_reviewer (order_id,reviewer_id),
  CONSTRAINT chk_review_rating CHECK (rating BETWEEN 1 AND 5),
  CONSTRAINT chk_review_parties CHECK (
    (reviewer_id = buyer_id AND reviewee_id = seller_id)
    OR (reviewer_id = seller_id AND reviewee_id = buyer_id)
  ),
  CONSTRAINT fk_review_order_parties FOREIGN KEY (order_id,buyer_id,seller_id) REFERENCES market_order(order_id,buyer_id,seller_id) ON DELETE RESTRICT,
  CONSTRAINT fk_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_review_reviewee FOREIGN KEY (reviewee_id) REFERENCES user(user_id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE report (
  report_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  reporter_id BIGINT UNSIGNED NOT NULL,
  target_type ENUM('PRODUCT','USER','MESSAGE','REVIEW') NOT NULL,
  target_product_id BIGINT UNSIGNED NULL,
  target_user_id BIGINT UNSIGNED NULL,
  target_message_id BIGINT UNSIGNED NULL,
  target_review_id BIGINT UNSIGNED NULL,
  reason VARCHAR(120) NOT NULL,
  details TEXT NULL,
  assigned_at DATETIME NULL,
  status ENUM('PENDING','IN_PROGRESS','RESOLVED','DISMISSED','ESCALATED') NOT NULL DEFAULT 'PENDING',
  handled_by BIGINT UNSIGNED NULL,
  handled_at DATETIME NULL,
  resolution_note VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (report_id),
  CONSTRAINT chk_report_target_type CHECK (
    (target_type = 'PRODUCT' AND target_product_id IS NOT NULL AND target_user_id IS NULL AND target_message_id IS NULL AND target_review_id IS NULL)
    OR (target_type = 'USER' AND target_product_id IS NULL AND target_user_id IS NOT NULL AND target_message_id IS NULL AND target_review_id IS NULL)
    OR (target_type = 'MESSAGE' AND target_product_id IS NULL AND target_user_id IS NULL AND target_message_id IS NOT NULL AND target_review_id IS NULL)
    OR (target_type = 'REVIEW' AND target_product_id IS NULL AND target_user_id IS NULL AND target_message_id IS NULL AND target_review_id IS NOT NULL)
  ),
  CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_report_handler_user FOREIGN KEY (handled_by) REFERENCES user(user_id) ON DELETE SET NULL,
  CONSTRAINT fk_report_target_product FOREIGN KEY (target_product_id) REFERENCES product(product_id) ON DELETE RESTRICT,
  CONSTRAINT fk_report_target_user FOREIGN KEY (target_user_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_report_target_message FOREIGN KEY (target_message_id) REFERENCES message(message_id) ON DELETE RESTRICT,
  CONSTRAINT fk_report_target_review FOREIGN KEY (target_review_id) REFERENCES review(review_id) ON DELETE RESTRICT,
  KEY idx_report_status_time (status,created_at),
  KEY idx_report_target (target_type,target_product_id,target_user_id,target_message_id,target_review_id)
) ENGINE=InnoDB;

CREATE TABLE support_ticket (
  ticket_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  requester_id BIGINT UNSIGNED NOT NULL,
  assigned_at DATETIME NULL,
  assigned_admin_id BIGINT UNSIGNED NULL,
  subject VARCHAR(180) NOT NULL,
  description TEXT NOT NULL,
  priority ENUM('LOW','NORMAL','HIGH','URGENT') NOT NULL DEFAULT 'NORMAL',
  status ENUM('OPEN','IN_PROGRESS','RESOLVED','CLOSED') NOT NULL DEFAULT 'OPEN',
  resolution_note VARCHAR(1000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  resolved_at DATETIME NULL,
  PRIMARY KEY (ticket_id),
  UNIQUE KEY uq_support_ticket_id_requester (ticket_id,requester_id),
  UNIQUE KEY uq_support_ticket_id_admin (ticket_id,assigned_admin_id),
  CONSTRAINT fk_support_ticket_requester FOREIGN KEY (requester_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_support_ticket_admin_user FOREIGN KEY (assigned_admin_id) REFERENCES user(user_id) ON DELETE SET NULL,
  KEY idx_support_ticket_requester_status (requester_id,status,created_at),
  KEY idx_support_ticket_admin_status (assigned_admin_id,status,created_at)
) ENGINE=InnoDB;

CREATE TABLE support_ticket_message (
  message_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  ticket_id BIGINT UNSIGNED NOT NULL,
  sender_id BIGINT UNSIGNED NOT NULL,
  body TEXT NOT NULL,
  sent_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at DATETIME NULL,
  PRIMARY KEY (message_id),
  CONSTRAINT fk_support_ticket_message_ticket FOREIGN KEY (ticket_id) REFERENCES support_ticket(ticket_id) ON DELETE RESTRICT,
  CONSTRAINT fk_support_ticket_message_sender FOREIGN KEY (sender_id) REFERENCES user(user_id) ON DELETE RESTRICT,
  KEY idx_support_ticket_message_ticket_time (ticket_id,sent_at)
) ENGINE=InnoDB;

DELIMITER //
CREATE TRIGGER trg_support_ticket_message_before_insert
BEFORE INSERT ON support_ticket_message
FOR EACH ROW
BEGIN
  DECLARE ticket_requester_id BIGINT UNSIGNED DEFAULT NULL;
  DECLARE ticket_admin_id BIGINT UNSIGNED DEFAULT NULL;
  DECLARE ticket_status VARCHAR(20) DEFAULT NULL;

  SELECT requester_id, assigned_admin_id, status
  INTO ticket_requester_id, ticket_admin_id, ticket_status
  FROM support_ticket
  WHERE ticket_id = NEW.ticket_id
  FOR UPDATE;

  IF ticket_status IS NULL OR ticket_status NOT IN ('OPEN','IN_PROGRESS') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Messages are allowed only on open or in-progress support tickets';
  END IF;

  IF NEW.sender_id <> ticket_requester_id
     AND (ticket_admin_id IS NULL OR NEW.sender_id <> ticket_admin_id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Only the ticket requester or assigned admin may send messages';
  END IF;
END//
DELIMITER ;

CREATE TABLE login_attempt (
  attempt_key VARCHAR(80) CHARACTER SET ascii PRIMARY KEY,
  started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  failures INT UNSIGNED NOT NULL DEFAULT 0,
  blocked_until DATETIME NULL,
  INDEX idx_attempt_started (started_at)
) ENGINE=InnoDB;

CREATE TABLE order_dispute (
  investigator_id BIGINT UNSIGNED NULL,
  assigned_at DATETIME NULL,
  recommendation TEXT NULL,
  evidence_request TEXT NULL,
  awaiting_evidence BOOLEAN NOT NULL DEFAULT FALSE,
  CONSTRAINT fk_dispute_investigator_user FOREIGN KEY (investigator_id) REFERENCES user(user_id),
  dispute_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT UNSIGNED NOT NULL,
  opened_by BIGINT UNSIGNED NOT NULL,
  reason VARCHAR(500) NOT NULL,
  evidence TEXT NOT NULL,
  opened_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  decision ENUM('COMPLETE','DISMISS','REFUND','COD_RETURN') NULL,
  decided_by BIGINT UNSIGNED NULL,
  resolution VARCHAR(500) NULL,
  returned BOOLEAN NOT NULL DEFAULT FALSE,
  decided_at DATETIME NULL,
  FOREIGN KEY (order_id) REFERENCES market_order(order_id),
  KEY idx_dispute_order (order_id,decision),
  KEY idx_dispute_decided (decided_at)
) ENGINE=InnoDB;

CREATE TABLE admin_audit (
  audit_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  actor_id BIGINT UNSIGNED NULL,
  actor_name VARCHAR(100) NOT NULL,
  action_name VARCHAR(60) NOT NULL,
  target_id BIGINT UNSIGNED NOT NULL,
  detail TEXT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_audit_target (action_name,target_id)
) ENGINE=InnoDB;

CREATE TABLE moderation_notice (
  notice_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  audit_id BIGINT UNSIGNED NOT NULL,
  title VARCHAR(200) NOT NULL,
  reason VARCHAR(500) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at DATETIME NULL,
  KEY idx_notice_user (user_id,created_at),
  FOREIGN KEY (audit_id) REFERENCES admin_audit(audit_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS admin_notification_read (
  admin_id BIGINT UNSIGNED NOT NULL,
  event_kind VARCHAR(32) NOT NULL,
  event_id BIGINT UNSIGNED NOT NULL,
  read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (admin_id, event_kind, event_id),
  FOREIGN KEY (admin_id) REFERENCES user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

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
