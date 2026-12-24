import test from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from '../src/server.js';

async function withServer(options, fn) {
  const logs = [];
  const server = createServer({ log: (l) => logs.push(l), ...options });
  await new Promise((r) => server.listen(0, '127.0.0.1', r));
  const base = `http://127.0.0.1:${server.address().port}`;
  try { await fn(base, logs); } finally { await new Promise((r) => server.close(r)); }
}
const post = (base, path, body, raw) =>
  fetch(base + path, { method: 'POST', headers: { 'content-type': 'application/json' }, body: raw ?? JSON.stringify(body) });

test('health', () => withServer({}, async (base) => {
  const r = await fetch(base + '/v1/health');
  assert.equal(r.status, 200);
  assert.deepEqual(await r.json(), { status: 'ok' });
}));

test('analyze returns the contract shape', () => withServer({}, async (base) => {
  const r = await post(base, '/v1/analyze', { kind: 'USSD', content: '*182*1*1*0788123456*5000#', locale: 'rw' });
  assert.equal(r.status, 200);
  assert.match(r.headers.get('content-type'), /application\/json/);
  const v = await r.json();
  assert.deepEqual(Object.keys(v).sort(), ['decoded', 'level', 'reasons', 'risk']);
  assert.equal(v.level, 'DANGEROUS');
  assert.equal(v.decoded.amountRwf, 5000);
}));

test('validation errors use the contract error body', () => withServer({}, async (base) => {
  for (const body of [{ kind: 'NOPE', content: 'x' }, { kind: 'MESSAGE', content: '' }, { kind: 'MESSAGE', content: 'x'.repeat(2001) }, { kind: 'MESSAGE' }]) {
    const r = await post(base, '/v1/analyze', body);
    assert.equal(r.status, 400);
    assert.equal((await r.json()).error, 'invalid_request');
  }
  assert.equal((await post(base, '/v1/analyze', null, '{not json')).status, 400);
  assert.equal((await post(base, '/v1/analyze', null, JSON.stringify({ kind: 'MESSAGE', content: 'x'.repeat(20_000) }))).status, 400);
}));

test('unknown route is 404, wrong method is 405', () => withServer({}, async (base) => {
  assert.equal((await fetch(base + '/nope')).status, 404);
  assert.equal((await fetch(base + '/v1/analyze')).status, 405);
}));

test('rate limit answers 429 with Retry-After', () => withServer({ ratePerMinute: 3 }, async (base) => {
  const body = { kind: 'MESSAGE', content: 'hello there friend' };
  for (let i = 0; i < 3; i++) assert.equal((await post(base, '/v1/analyze', body)).status, 200);
  const r = await post(base, '/v1/analyze', body);
  assert.equal(r.status, 429);
  assert.ok(Number(r.headers.get('retry-after')) >= 1);
  assert.equal((await r.json()).error, 'rate_limited');
}));

test('PRIVACY: request text is never logged', () => withServer({}, async (base, logs) => {
  const secret = 'SECRET-TEXT-0788999888 please return the money';
  await post(base, '/v1/analyze', { kind: 'MESSAGE', content: secret });
  await post(base, '/v1/analyze', { kind: 'LINK', content: 'http://secret-host.example/abc' });
  assert.ok(logs.length >= 2);
  const all = logs.join('\n');
  assert.ok(!all.includes('SECRET-TEXT'));
  assert.ok(!all.includes('0788999888'));
  assert.ok(!all.includes('secret-host'));
}));

test('reports are the only thing stored, and only when asked', () => {
  const saved = [];
  const reports = { add: async (r) => { saved.push(r); }, ping: async () => {} };
  return withServer({ reports }, async (base) => {
    await post(base, '/v1/analyze', { kind: 'MESSAGE', content: 'not stored please' });
    assert.equal(saved.length, 0);
    const r = await post(base, '/v1/reports', { kind: 'MESSAGE', content: 'a scam I want to report', note: 'asked for PIN', locale: 'en' });
    assert.equal(r.status, 202);
    assert.deepEqual(saved, [{ kind: 'MESSAGE', content: 'a scam I want to report', note: 'asked for PIN', locale: 'en' }]);
  });
});

test('reports are refused when there is nowhere to keep them', () => withServer({}, async (base) => {
  const r = await post(base, '/v1/reports', { kind: 'MESSAGE', content: 'x scam' });
  assert.equal(r.status, 503);
}));

test('a failing database is a clean 503 and health says degraded', () => {
  const reports = { add: async () => { throw new Error('db down: secret detail'); }, ping: async () => { throw new Error('down'); } };
  return withServer({ reports }, async (base, logs) => {
    const r = await post(base, '/v1/reports', { kind: 'MESSAGE', content: 'a scam I report' });
    assert.equal(r.status, 503);
    assert.ok(!(await r.text()).includes('secret detail'));
    assert.equal((await fetch(base + '/v1/health')).status, 503);
  });
});
