import { createHash } from 'node:crypto';
import pg from 'pg';
import { toLocal } from './registry.js';

export function connect(connectionString) {
  const pool = new pg.Pool({ connectionString, max: 5, connectionTimeoutMillis: 3000, idleTimeoutMillis: 30_000 });
  // An idle connection dropping must not crash the server.
  pool.on('error', (err) => console.error(JSON.stringify({ msg: 'db idle client error', message: err.message })));
  return pool;
}

const fingerprint = (kind, content) =>
  createHash('sha256').update(`${kind}\n${content.normalize('NFKC').trim().replace(/\s+/g, ' ').toLowerCase()}`).digest('hex');

/** Where user-sent reports go. The same text reported again just raises the count. */
export function reportStore(pool) {
  return {
    async add({ kind, content, note, locale }) {
      await pool.query(
        `INSERT INTO scam_reports (content_hash, kind, content, locale, note)
         VALUES ($1, $2, $3, $4, $5)
         ON CONFLICT (content_hash) DO UPDATE
           SET report_count = scam_reports.report_count + 1, last_reported_at = now()`,
        [fingerprint(kind, content), kind, content, locale ?? null, note ? String(note).slice(0, 500) : null],
      );
    },
    async ping() {
      await pool.query('SELECT 1');
    },
  };
}

/** Refills [registry] (a Set of local-format numbers) from the database, in place. */
export async function refreshRegistry(pool, registry) {
  const { rows } = await pool.query('SELECT number FROM registry_numbers');
  const fresh = new Set(rows.map((r) => toLocal(r.number)).filter(Boolean));
  registry.clear();
  for (const n of fresh) registry.add(n);
  return registry.size;
}
