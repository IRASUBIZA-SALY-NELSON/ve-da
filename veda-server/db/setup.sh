#!/usr/bin/env bash
# One-time (and safe to re-run): creates the local database cluster, the `veda` database and the
# limited `veda_app` user. The generated password goes only into db/.env (mode 600).
set -euo pipefail
PGBIN=${PGBIN:-/usr/lib/postgresql/17/bin}
DIR=$(cd "$(dirname "$0")" && pwd)

if [ ! -d "$DIR/pgdata" ]; then
  "$PGBIN/initdb" -D "$DIR/pgdata" -E UTF8 --locale=C.UTF-8 --auth-local=trust --auth-host=scram-sha-256 >/dev/null
fi
"$DIR/start.sh"

if [ ! -f "$DIR/.env" ]; then
  PASSWORD=$(openssl rand -hex 24)
  umask 077
  echo "DATABASE_URL=postgres://veda_app:$PASSWORD@127.0.0.1:5433/veda" > "$DIR/.env"
fi
PASSWORD=$(sed -E 's#^DATABASE_URL=postgres://veda_app:([^@]+)@.*#\1#' "$DIR/.env")

PSQL=("$PGBIN/psql" -h "$DIR/run" -p 5433 -d postgres -v ON_ERROR_STOP=1 -q)
"${PSQL[@]}" <<SQL
DO \$\$ BEGIN
  IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'veda_app') THEN
    CREATE ROLE veda_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE;
  END IF;
END \$\$;
ALTER ROLE veda_app PASSWORD '$PASSWORD';
SQL
if ! "${PSQL[@]}" -tAc "SELECT 1 FROM pg_database WHERE datname='veda'" | grep -q 1; then
  "${PSQL[@]}" -c "CREATE DATABASE veda OWNER veda_app ENCODING 'UTF8' TEMPLATE template0 LC_COLLATE 'C.UTF-8' LC_CTYPE 'C.UTF-8'"
fi
"${PSQL[@]}" -c "REVOKE ALL ON DATABASE veda FROM PUBLIC; GRANT CONNECT ON DATABASE veda TO veda_app;"
echo "Database 'veda' and user 'veda_app' are ready. Connection string is in db/.env"
