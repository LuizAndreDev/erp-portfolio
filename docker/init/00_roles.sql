-- roda automaticamente no primeiro init do container

-- 1) roles (sempre garante senha correta)
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'erp_owner') THEN
CREATE ROLE erp_owner LOGIN PASSWORD 'owner_pw';
END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'erp_app') THEN
CREATE ROLE erp_app LOGIN PASSWORD 'app_pw';
END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'erp_worker') THEN
CREATE ROLE erp_worker LOGIN PASSWORD 'worker_pw' BYPASSRLS;
END IF;
END $$;

ALTER ROLE erp_owner PASSWORD 'owner_pw';
ALTER ROLE erp_app PASSWORD 'app_pw';
ALTER ROLE erp_worker PASSWORD 'worker_pw';

-- 2) extensões (assim o Flyway só “noopa” no CREATE EXTENSION IF NOT EXISTS)
CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS pg_stat_statements;

-- 3) grants base
GRANT CONNECT ON DATABASE erp TO erp_owner, erp_app, erp_worker;
GRANT USAGE ON SCHEMA public TO erp_app, erp_worker;
GRANT CREATE ON SCHEMA public TO erp_owner;

-- 4) default privileges para tudo que o Flyway criar como erp_owner
ALTER DEFAULT PRIVILEGES FOR ROLE erp_owner IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO erp_app;

ALTER DEFAULT PRIVILEGES FOR ROLE erp_owner IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO erp_worker;

ALTER DEFAULT PRIVILEGES FOR ROLE erp_owner IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO erp_app;

ALTER DEFAULT PRIVILEGES FOR ROLE erp_owner IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO erp_worker;