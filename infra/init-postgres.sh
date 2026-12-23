#!/bin/sh
# Production first-boot initialization only. Runtime/migration role has no global privileges.
set -eu
psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" --set=ON_ERROR_STOP=1 --set=app_password="$APP_DB_PASSWORD" <<'SQL'
CREATE ROLE krikbuzz LOGIN PASSWORD :'app_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
ALTER DATABASE krikbuzz OWNER TO krikbuzz;
ALTER SCHEMA public OWNER TO krikbuzz;
REVOKE ALL ON DATABASE krikbuzz FROM PUBLIC;
GRANT CONNECT ON DATABASE krikbuzz TO krikbuzz;
SQL
