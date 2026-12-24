import http from 'node:http';
import { analyze, KINDS, MAX_INPUT } from './engine.js';

const MAX_BODY_BYTES = 8 * 1024;

/**
 * Builds the HTTP server described in API_CONTRACT.md.
 *
 * Privacy rule enforced here: the text of a request is never logged and never stored, EXCEPT on
 * POST /v1/reports, which a user triggers deliberately to report a scam.
 */
export function createServer({
  registry = new Set(),
  reports = null, // { add(report), ping() }: where user-sent reports are kept
  ratePerMinute = 120,
  now = () => Date.now(),
  log = (line) => console.log(line),
} = {}) {
  const hits = new Map(); // ip -> recent request timestamps (rate limit only)

  function rateLimited(ip) {
    const t = now();
    const recent = (hits.get(ip) ?? []).filter((x) => t - x < 60_000);
    recent.push(t);
    hits.set(ip, recent);
    if (hits.size > 10_000) for (const [k, v] of hits) if (t - v[v.length - 1] > 60_000) hits.delete(k);
    return recent.length > ratePerMinute ? Math.ceil((60_000 - (t - recent[0])) / 1000) : 0;
  }

  const send = (res, status, body, headers = {}) => {
    res.writeHead(status, { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'no-store', ...headers });
    res.end(JSON.stringify(body));
  };
  const fail = (res, status, error, message, headers) => send(res, status, { error, message }, headers);

  async function readJson(req) {
    let size = 0;
    const chunks = [];
    for await (const chunk of req) {
      size += chunk.length;
      if (size > MAX_BODY_BYTES) throw Object.assign(new Error('body too large'), { code: 'too_large' });
      chunks.push(chunk);
    }
    try {
      return JSON.parse(Buffer.concat(chunks).toString('utf8'));
    } catch {
      throw Object.assign(new Error('body is not valid JSON'), { code: 'bad_json' });
    }
  }

  function validate(body) {
    if (!body || typeof body !== 'object') return 'body must be a JSON object';
    if (!KINDS.includes(body.kind)) return `kind must be one of ${KINDS.join(', ')}`;
    if (typeof body.content !== 'string' || body.content.trim().length < 1 || body.content.length > MAX_INPUT) {
      return `content must be 1-${MAX_INPUT} characters`;
    }
    return null;
  }

  return http.createServer(async (req, res) => {
    const started = process.hrtime.bigint();
    const ip = req.socket.remoteAddress ?? 'unknown';
    const path = (req.url ?? '').split('?')[0];
    try {
      if (path === '/v1/health') {
        if (req.method !== 'GET') return fail(res, 405, 'invalid_request', 'use GET', { allow: 'GET' });
        if (!reports?.ping) return send(res, 200, { status: 'ok' });
        try {
          await reports.ping();
          return send(res, 200, { status: 'ok', database: 'up' });
        } catch {
          return send(res, 503, { status: 'degraded', database: 'down' });
        }
      }
      if (path !== '/v1/analyze' && path !== '/v1/reports') return fail(res, 404, 'invalid_request', 'not found');
      if (req.method !== 'POST') return fail(res, 405, 'invalid_request', 'use POST', { allow: 'POST' });

      const wait = rateLimited(ip);
      if (wait) return fail(res, 429, 'rate_limited', 'too many requests', { 'retry-after': String(wait) });

      const body = await readJson(req);
      const problem = validate(body);
      if (problem) return fail(res, 400, 'invalid_request', problem);

      if (path === '/v1/reports') {
        // The one place content is kept: the user chose to report it.
        if (!reports) return fail(res, 503, 'unavailable', 'reports are not being accepted');
        await reports.add({ kind: body.kind, content: body.content, note: body.note, locale: body.locale });
        log(JSON.stringify({ route: 'report', kind: body.kind }));
        return send(res, 202, { status: 'received' });
      }

      const verdict = analyze(body.kind, body.content, { registry });
      const ms = Number(process.hrtime.bigint() - started) / 1e6;
      // Metadata only: never the content.
      log(JSON.stringify({ route: 'analyze', kind: body.kind, level: verdict.level, risk: verdict.risk, reasons: verdict.reasons, ms: Math.round(ms * 10) / 10 }));
      return send(res, 200, verdict);
    } catch (err) {
      if (err.code === 'too_large') return fail(res, 400, 'invalid_request', 'body too large');
      if (err.code === 'bad_json') return fail(res, 400, 'invalid_request', err.message);
      log(JSON.stringify({ route: 'error', message: err.message })); // never include request content
      return fail(res, 503, 'unavailable', 'temporary problem, try again');
    }
  });
}
