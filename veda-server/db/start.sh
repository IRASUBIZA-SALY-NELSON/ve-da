#!/usr/bin/env bash
# Starts the private local Postgres (data in db/pgdata, port 5433, localhost only).
set -euo pipefail
PGBIN=${PGBIN:-/usr/lib/postgresql/17/bin}
DIR=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$DIR/run"
if "$PGBIN/pg_ctl" -D "$DIR/pgdata" status >/dev/null 2>&1; then echo "already running"; exit 0; fi
"$PGBIN/pg_ctl" -D "$DIR/pgdata" -l "$DIR/postgres.log" -w \
  -o "-p 5433 -c listen_addresses=127.0.0.1 -c unix_socket_directories=$DIR/run" start
