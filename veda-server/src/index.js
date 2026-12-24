import { createServer } from './server.js';
import { connect, reportStore, refreshRegistry } from './db.js';
import { migrate } from './migrate.js';

const port = Number(process.env.PORT ?? 8787);
const host = process.env.HOST ?? '0.0.0.0';
if (!process.env.DATABASE_URL) {
  console.error('DATABASE_URL is not set. Locally: start the database with `npm run db:start` (it is read from db/.env).');
  process.exit(1);
}

const pool = connect(process.env.DATABASE_URL);
await migrate(pool);
const registry = new Set();
await refreshRegistry(pool, registry);
// Numbers vetted while the server runs take effect within a minute.
const refresher = setInterval(() => refreshRegistry(pool, registry).catch(() => {}), 60_000);
refresher.unref();

const server = createServer({ registry, reports: reportStore(pool) });
server.listen(port, host, () => {
  console.log(JSON.stringify({ msg: 'veda-server listening', host, port, registrySize: registry.size }));
});

// Finish in-flight requests, then close the database, before exiting (deploys, Ctrl+C).
for (const signal of ['SIGINT', 'SIGTERM']) {
  process.on(signal, () => server.close(async () => { await pool.end(); process.exit(0); }));
}
