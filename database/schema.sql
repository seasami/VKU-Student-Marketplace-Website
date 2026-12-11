CREATE DATABASE IF NOT EXISTS vku_student_marketplace
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE vku_student_marketplace;

CREATE TABLE user (
  user_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  email VARCHAR(254) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  display_name VARCHAR(100) NOT NULL,
  role ENUM('STUDENT','ADMIN') NOT NULL DEFAULT 'STUDENT',
  status ENUM('ACTIVE','LOCKED','DISABLED') NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_users_email (email),
  KEY idx_users_role_status (role,status)
) ENGINE=InnoDB;

CREATE TABLE student_profile (
  profile_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  student_code VARCHAR(30) NULL,
  faculty VARCHAR(120) NULL,
  major VARCHAR(120) NULL,
  phone VARCHAR(30) NULL,
  bio VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (profile_id),
  UNIQUE KEY uq_student_profile_user (user_id),
  UNIQUE KEY uq_student_code (student_code),
  CONSTRAINT fk_profiles_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE admin_profile (
  user_id BIGINT UNSIGNED NOT NULL,
  admin_code VARCHAR(40) NULL,
  full_name VARCHAR(160) NOT NULL,
  contact_email VARCHAR(254) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_admin_profiles_code (admin_code),
  CONSTRAINT fk_admin_profiles_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE category (
  category_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  parent_id BIGINT UNSIGNED NULL,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(500) NULL,
  status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (category_id),
  UNIQUE KEY uq_categories_name_parent (name,parent_id),
  CONSTRAINT fk_categories_parent FOREIGN KEY (parent_id) REFERENCES categories(category_id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE product (
  product_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  seller_id BIGINT UNSIGNED NOT NULL,
  category_id BIGINT UNSIGNED NOT NULL,
  title VARCHAR(180) NOT NULL,
  description TEXT NOT NULL,
  price DECIMAL(12,2) NOT NULL,
  item_condition ENUM('NEW','LIKE_NEW','GOOD','FAIR','FOR_PARTS') NOT NULL,
  status ENUM('DRAFT','ACTIVE','RESERVED','SOLD','HIDDEN','REMOVED') NOT NULL DEFAULT 'DRAFT',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (product_id),
  CONSTRAINT chk_products_price CHECK (price >= 0),
  CONSTRAINT fk_products_seller FOREIGN KEY (seller_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(category_id) ON DELETE RESTRICT,
  KEY idx_products_listing (status,category_id,created_at),
  KEY idx_products_seller (seller_id,status),
  FULLTEXT KEY ft_products_search (title,description)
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
  CONSTRAINT fk_product_details_product FOREIGN KEY (product_id) REFERENCES products(product_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE product_image (
  image_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  storage_path VARCHAR(500) NOT NULL,
  alt_text VARCHAR(180) NULL,
  sort_order SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (image_id),
  CONSTRAINT fk_images_product FOREIGN KEY (product_id) REFERENCES products(product_id) ON DELETE CASCADE,
  KEY idx_images_product_sort (product_id,sort_order)
) ENGINE=InnoDB;

CREATE TABLE favorite (
  user_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id,product_id),
  CONSTRAINT fk_favorites_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_favorites_product FOREIGN KEY (product_id) REFERENCES products(product_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE order (
  order_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  product_id BIGINT UNSIGNED NOT NULL,
  buyer_id BIGINT UNSIGNED NOT NULL,
  seller_id BIGINT UNSIGNED NOT NULL,
  status ENUM('PENDING_SELLER','REJECTED','PENDING_PAYMENT','PAID_SIMULATED','AWAITING_CONFIRMATION','COMPLETED','CANCELLED','DISPUTED','EXPIRED') NOT NULL DEFAULT 'PENDING_SELLER',
  item_amount DECIMAL(12,2) NOT NULL,
  currency CHAR(3) NOT NULL DEFAULT 'VND',
  accepted_at DATETIME NULL,
  paid_at DATETIME NULL,
  buyer_confirmed_at DATETIME NULL,
  seller_confirmed_at DATETIME NULL,
  completed_at DATETIME NULL,
  cancelled_at DATETIME NULL,
  cancel_reason VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (order_id),
  CONSTRAINT chk_orders_amount CHECK (item_amount >= 0),
  CONSTRAINT chk_orders_parties CHECK (buyer_id <> seller_id),
  CONSTRAINT fk_orders_product FOREIGN KEY (product_id) REFERENCES products(product_id) ON DELETE RESTRICT,
  CONSTRAINT fk_orders_buyer FOREIGN KEY (buyer_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_orders_seller FOREIGN KEY (seller_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  KEY idx_orders_buyer (buyer_id,status,created_at),
  KEY idx_orders_seller (seller_id,status,created_at),
  KEY idx_orders_product (product_id,status)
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
  CONSTRAINT chk_conversation_parties CHECK (buyer_id <> seller_id),
  CONSTRAINT fk_conversations_product FOREIGN KEY (product_id) REFERENCES products(product_id) ON DELETE RESTRICT,
  CONSTRAINT fk_conversations_buyer FOREIGN KEY (buyer_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_conversations_seller FOREIGN KEY (seller_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_conversations_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE message (
  message_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  conversation_id BIGINT UNSIGNED NOT NULL,
  sender_id BIGINT UNSIGNED NOT NULL,
  body TEXT NOT NULL,
  sent_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at DATETIME NULL,
  PRIMARY KEY (message_id),
  CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations(conversation_id) ON DELETE CASCADE,
  CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  KEY idx_messages_conversation_time (conversation_id,sent_at)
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
  CONSTRAINT fk_order_history_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
  CONSTRAINT fk_order_history_user FOREIGN KEY (changed_by) REFERENCES users(user_id) ON DELETE SET NULL,
  KEY idx_order_history_order_time (order_id,created_at)
) ENGINE=InnoDB;

CREATE TABLE platform_fee_rule (
  fee_rule_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  fee_rate DECIMAL(7,6) NOT NULL,
  effective_from DATETIME NOT NULL,
  effective_to DATETIME NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (fee_rule_id),
  CONSTRAINT chk_fee_rate CHECK (fee_rate >= 0 AND fee_rate <= 1),
  KEY idx_fee_rules_active_dates (is_active,effective_from,effective_to)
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
  UNIQUE KEY uq_payment_codes_hash (code_hash),
  CONSTRAINT chk_payment_codes_amount CHECK (amount >= 0),
  CONSTRAINT fk_payment_codes_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE RESTRICT,
  KEY idx_payment_codes_order_status (order_id,status)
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
  status ENUM('PAID_SIMULATED','REFUNDED_SIMULATED') NOT NULL DEFAULT 'PAID_SIMULATED',
  confirmed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (payment_id),
  UNIQUE KEY uq_payments_order (order_id),
  UNIQUE KEY uq_payments_code (payment_code_id),
  CONSTRAINT chk_payments_amounts CHECK (amount >= 0 AND fee_amount >= 0 AND seller_net_amount >= 0),
  CONSTRAINT chk_payments_fee_rate CHECK (fee_rate_snapshot >= 0 AND fee_rate_snapshot <= 1),
  CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE RESTRICT,
  CONSTRAINT fk_payments_code FOREIGN KEY (payment_code_id) REFERENCES payment_codes(payment_code_id) ON DELETE RESTRICT,
  CONSTRAINT fk_payments_fee_rule FOREIGN KEY (fee_rule_id) REFERENCES platform_fee_rules(fee_rule_id) ON DELETE SET NULL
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
  CONSTRAINT fk_wallet_seller FOREIGN KEY (seller_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_wallet_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE RESTRICT,
  CONSTRAINT fk_wallet_withdrawal FOREIGN KEY (withdrawal_id) REFERENCES withdrawal_request(withdrawal_id) ON DELETE RESTRICT,
  KEY idx_wallet_seller_time (seller_id,created_at),
  KEY idx_wallet_order (order_id)
) ENGINE=InnoDB;

CREATE TABLE withdrawal_request (
  withdrawal_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  seller_id BIGINT UNSIGNED NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  status ENUM('PENDING','APPROVED_SIMULATED','REJECTED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  requested_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  processed_at DATETIME NULL,
  processed_by BIGINT UNSIGNED NULL,
  seller_note VARCHAR(500) NULL,
  admin_note VARCHAR(500) NULL,
  PRIMARY KEY (withdrawal_id),
  CONSTRAINT chk_withdrawal_amount CHECK (amount > 0),
  CONSTRAINT fk_withdrawals_seller FOREIGN KEY (seller_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_withdrawals_admin FOREIGN KEY (processed_by) REFERENCES users(user_id) ON DELETE SET NULL,
  KEY idx_withdrawals_seller_status (seller_id,status,requested_at)
) ENGINE=InnoDB;

CREATE TABLE review (
  review_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id BIGINT UNSIGNED NOT NULL,
  reviewer_id BIGINT UNSIGNED NOT NULL,
  reviewee_id BIGINT UNSIGNED NOT NULL,
  rating TINYINT UNSIGNED NOT NULL,
  comment VARCHAR(1000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (review_id),
  UNIQUE KEY uq_reviews_order (order_id),
  CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
  CONSTRAINT chk_reviews_parties CHECK (reviewer_id <> reviewee_id),
  CONSTRAINT fk_reviews_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE RESTRICT,
  CONSTRAINT fk_reviews_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_reviews_reviewee FOREIGN KEY (reviewee_id) REFERENCES users(user_id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE report (
  report_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  reporter_id BIGINT UNSIGNED NOT NULL,
  target_type ENUM('PRODUCT','USER','MESSAGE','REVIEW') NOT NULL,
  target_id BIGINT UNSIGNED NOT NULL,
  reason VARCHAR(120) NOT NULL,
  details TEXT NULL,
  status ENUM('PENDING','IN_PROGRESS','RESOLVED','DISMISSED') NOT NULL DEFAULT 'PENDING',
  handled_by BIGINT UNSIGNED NULL,
  handled_at DATETIME NULL,
  resolution_note VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (report_id),
  CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_id) REFERENCES users(user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_reports_handler FOREIGN KEY (handled_by) REFERENCES users(user_id) ON DELETE SET NULL,
  KEY idx_reports_status_time (status,created_at),
  KEY idx_reports_target (target_type,target_id)
) ENGINE=InnoDB;
