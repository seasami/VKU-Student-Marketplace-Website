\set ON_ERROR_STOP on
BEGIN;
-- Never reuse a pre-existing schema or role.
CREATE SCHEMA marketplace;
SET LOCAL search_path = marketplace;
CREATE ROLE market_app LOGIN;
ALTER ROLE market_app IN DATABASE defaultdb SET search_path = marketplace;
\ir schema.sql
GRANT USAGE ON SCHEMA marketplace TO market_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA marketplace TO market_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA marketplace TO market_app;
COMMIT;
