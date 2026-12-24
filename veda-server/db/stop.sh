#!/usr/bin/env bash
set -euo pipefail
PGBIN=${PGBIN:-/usr/lib/postgresql/17/bin}
DIR=$(cd "$(dirname "$0")" && pwd)
"$PGBIN/pg_ctl" -D "$DIR/pgdata" -m fast stop
