import { connect, refreshRegistry } from './db.js';
import { toLocal } from './registry.js';

const usage = `Usage: node src/cli.js <command>
  reports [status] [limit]   list reports, most reported first (status: new|confirmed|rejected)
  confirm <id>               mark a report as a confirmed scam
  reject <id>                mark a report as not a scam
  block <07XXXXXXXX>         add a vetted scam number to the registry
  unblock <07XXXXXXXX>       remove a number from the registry
  purge [months]             delete reports not seen for N months (default 12)`;

if (!process.env.DATABASE_URL) throw new Error('DATABASE_URL is not set');
const pool = connect(process.env.DATABASE_URL);
const [cmd, a, b] = process.argv.slice(2);
try {
  if (cmd === 'reports') {
    const status = ['new', 'confirmed', 'rejected'].includes(a) ? a : null;
    const limit = Number(status ? b : a) || 20;
    const { rows } = await pool.query(
      `SELECT id, status, report_count, kind, left(content, 90) AS preview, last_reported_at
         FROM scam_reports WHERE ($1::text IS NULL OR status = $1)
        ORDER BY report_count DESC, last_reported_at DESC LIMIT $2`, [status, limit]);
    console.table(rows.map((r) => ({ ...r, last_reported_at: r.last_reported_at.toISOString().slice(0, 16) })));
  } else if (cmd === 'confirm' || cmd === 'reject') {
    const r = await pool.query('UPDATE scam_reports SET status = $2 WHERE id = $1', [Number(a), cmd === 'confirm' ? 'confirmed' : 'rejected']);
    console.log(r.rowCount ? 'ok' : 'no such report');
  } else if (cmd === 'block' || cmd === 'unblock') {
    const n = toLocal(a ?? '');
    if (!n) throw new Error('not a Rwandan mobile number (07XXXXXXXX)');
    if (cmd === 'block') await pool.query("INSERT INTO registry_numbers (number, source) VALUES ($1, 'manual') ON CONFLICT DO NOTHING", [n]);
    else await pool.query('DELETE FROM registry_numbers WHERE number = $1', [n]);
    console.log(`${cmd}ed ${n}; registry now ${await refreshRegistry(pool, new Set())} numbers (the server picks it up within a minute)`);
  } else if (cmd === 'purge') {
    const months = Number(a) || 12;
    const r = await pool.query("DELETE FROM scam_reports WHERE last_reported_at < now() - make_interval(months => $1)", [months]);
    console.log(`deleted ${r.rowCount} reports older than ${months} months`);
  } else {
    console.log(usage);
  }
} finally {
  await pool.end();
}
