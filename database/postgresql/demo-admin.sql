-- Run with psql on a dedicated demo database only. Never overwrite an existing account.
\set ON_ERROR_STOP on
\getenv admin_hash DEMO_ADMIN_BCRYPT
BEGIN;
CREATE TEMP TABLE demo_secret (
  hash text NOT NULL CHECK (hash ~ '^\$2a\$1[0-4]\$[./A-Za-z0-9]{53}$')
) ON COMMIT DROP;
INSERT INTO demo_secret VALUES (:'admin_hash');
WITH created AS (
  INSERT INTO app_user(username,email,password_hash,role)
  SELECT 'admin_demo','admin_demo@example.com',hash,'ADMIN' FROM demo_secret
  ON CONFLICT DO NOTHING
  RETURNING user_id
)
INSERT INTO admin(user_id,fullname,admin_code,department)
SELECT user_id,'Quản trị viên demo','ADMIN-DEMO','VKU Marketplace' FROM created;
COMMIT;
\unset admin_hash
