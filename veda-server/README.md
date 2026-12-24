# veda-server

Cloud API for Veda (see `../API_CONTRACT.md` and `../openapi.yaml`). Node.js 22 with PostgreSQL (the only dependency is the `pg` driver).

```bash
npm test          # 33 tests: detection rules, HTTP contract, privacy guarantees
npm start         # listens on 0.0.0.0:8787  (PORT / HOST to change)
```

## Try it
```bash
curl localhost:8787/v1/health
curl -X POST localhost:8787/v1/analyze -H 'content-type: application/json' \
  -d '{"kind":"USSD","content":"*182*1*1*0788123456*5000#","locale":"en"}'
```

## Use with the phone on this computer (USB)
```bash
adb reverse tcp:8787 tcp:8787      # the debug app talks to http://localhost:8787/
```

## Privacy guarantees (enforced by tests)
- Request text is **never logged** and never written to disk. Logs hold only kind, level, risk, reason codes and timing.
- The only thing ever stored is a report the user sends on purpose (`POST /v1/reports`, kept in the `scam_reports` table).

## Scam registry
The `registry_numbers` table starts **empty**: nobody is accused without evidence.
Add a number only after a person has vetted user reports (`npm run admin -- block 07XXXXXXXX`). The server reloads the registry every minute.

## Before real users
This runs on one machine. For everyone on the network it must run on an always-on host with HTTPS at the
zero-rated hostname (`api.zero.vedalabs.rw`), behind Cloudflare, with device authentication (API_CONTRACT.md
section 8) and a process manager (systemd/Docker). Rate limiting here is per-process and in memory.


## Database (PostgreSQL)

Veda keeps almost nothing. `/v1/analyze` stores and logs **nothing**. Only two things are stored:

| Table | What | Who writes it |
|---|---|---|
| `scam_reports` | A scam the user chose to report from a red warning. The same text reported again raises `report_count`. Status: `new` / `confirmed` / `rejected`. | `POST /v1/reports` |
| `registry_numbers` | Scam phone numbers a human has vetted. The engine flags them as dangerous. | you, via `npm run admin` |

Schema changes live in `migrations/*.sql` and are applied automatically at startup (each once).

### Local database (no sudo, nothing installed system-wide)

A private Postgres 17 lives inside this project: data in `db/pgdata`, port **5433**, localhost only.
The database `veda` is owned by a limited user `veda_app` (not a superuser, cannot create databases).
Its random password exists only in `db/.env` (mode 600, git-ignored).

```bash
npm run db:setup    # once: creates the cluster, database, user and tables
npm run db:start    # after a reboot
npm run db:stop
npm start           # the server reads db/.env by itself
npm test            # includes tests against the real local database
```

### Reviewing reports

```bash
npm run admin -- reports            # most reported first
npm run admin -- confirm 7          # mark report 7 as a real scam
npm run admin -- block 0788123456   # add a vetted number to the registry
npm run admin -- purge 12           # delete reports not seen for 12 months
```

### Production

Set `DATABASE_URL` to a managed PostgreSQL (with TLS and daily backups) and run `npm run db:migrate`
once. Run `purge` on a schedule so reports are not kept forever.
