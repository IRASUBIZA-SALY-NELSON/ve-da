import test from 'node:test';
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { connect, reportStore, refreshRegistry } from '../src/db.js';
import { migrate } from '../src/migrate.js';

// Runs against the real local database (npm run db:setup). Skipped when there is none.
const url = process.env.DATABASE_URL;
const skip = url ? false : 'DATABASE_URL not set';

test('migrations are applied once and are repeatable', { skip }, async () => {
  const pool = connect(url);
  try {
    await migrate(pool);
    assert.deepEqual(await migrate(pool), []);
    const { rows } = await pool.query("SELECT to_regclass('scam_reports') AS a, to_regclass('registry_numbers') AS b");
    assert.ok(rows[0].a && rows[0].b);
  } finally { await pool.end(); }
});

test('the same report twice is one row with a count of two', { skip }, async () => {
  const pool = connect(url);
  const marker = `TEST-${randomUUID()}`;
  try {
    const store = reportStore(pool);
    await store.add({ kind: 'MESSAGE', content: `Send your PIN ${marker}`, note: 'n', locale: 'en' });
    await store.add({ kind: 'MESSAGE', content: `  send your pin ${marker}  `, locale: 'rw' });
    const { rows } = await pool.query('SELECT report_count, status FROM scam_reports WHERE content LIKE $1', [`%${marker}%`]);
    assert.equal(rows.length, 1);
    assert.equal(rows[0].report_count, 2);
    assert.equal(rows[0].status, 'new');
    await store.ping();
  } finally {
    await pool.query('DELETE FROM scam_reports WHERE content ILIKE $1', [`%${marker}%`]);
    await pool.end();
  }
});

test('the database refuses bad data and the app user cannot create databases', { skip }, async () => {
  const pool = connect(url);
  try {
    await assert.rejects(pool.query("INSERT INTO scam_reports (content_hash, kind, content) VALUES ('x', 'EMAIL', 'hi')"));
    await assert.rejects(pool.query("INSERT INTO registry_numbers (number) VALUES ('12345')"));
    await assert.rejects(pool.query('CREATE DATABASE should_not_work'));
  } finally { await pool.end(); }
});

test('registry numbers load into the engine set', { skip }, async () => {
  const pool = connect(url);
  const number = '0789990001';
  try {
    await pool.query("INSERT INTO registry_numbers (number, source) VALUES ($1, 'test') ON CONFLICT DO NOTHING", [number]);
    const set = new Set(['0780000000']);
    await refreshRegistry(pool, set);
    assert.ok(set.has(number));
    assert.ok(!set.has('0780000000'), 'refresh replaces the old contents');
  } finally {
    await pool.query('DELETE FROM registry_numbers WHERE number = $1', [number]);
    await pool.end();
  }
});
