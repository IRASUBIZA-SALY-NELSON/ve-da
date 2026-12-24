import test from 'node:test';
import assert from 'node:assert/strict';
import { analyze } from '../src/engine.js';

// DEMO numbers used only by tests; production registry starts empty.
const registry = new Set(['0780000001', '0780000002', '0730000003']);
const check = (kind, text) => analyze(kind, text, { registry });
const has = (v, code) => assert.ok(v.reasons.includes(code), `expected ${code} in ${v.reasons}`);

test('mistaken-transfer claim alone means verify first, not "scam"', () => {
  const v = check('MESSAGE', 'You have received 50,000 RWF from John. I sent it by mistake, please return it urgently');
  assert.equal(v.level, 'SUSPICIOUS');
  has(v, 'ACCIDENTAL_DEPOSIT');
  has(v, 'ASKS_RETURN_MONEY');
});
test('same claim in Kinyarwanda and French', () => {
  assert.equal(check('MESSAGE', 'Nakohereje 20000 FRW mu makosa, nyabuza uyagarure vuba').level, 'SUSPICIOUS');
  assert.equal(check('MESSAGE', "J'ai envoyé 30 000 FRW par erreur, merci de les renvoyer immédiatement").level, 'SUSPICIOUS');
});
test('a mistaken-transfer claim WITH a PIN request is dangerous', () => {
  const v = check('MESSAGE', 'I sent 50,000 RWF by mistake, please return it and send your PIN to confirm');
  assert.equal(v.level, 'DANGEROUS');
  has(v, 'ASKS_PIN');
});
test('disguised brand name still counts', () => {
  const v = check('MESSAGE', 'M_0_M_0: your account is blocked, send your PIN to verify');
  assert.equal(v.level, 'DANGEROUS');
  has(v, 'ASKS_PIN');
  has(v, 'IMPERSONATES_OPERATOR');
});
test('genuine balance message is safe', () => {
  const v = check('MESSAGE', 'MTN: You have received 5,000 RWF from John. New balance 12,000 RWF.');
  assert.equal(v.level, 'SAFE');
  assert.deepEqual(v.reasons, ['NOTHING_FOUND']);
});
test('awareness message about PIN is not flagged', () => {
  const v = check('MESSAGE', 'Never share your PIN with anyone, not even MTN staff.');
  assert.equal(v.level, 'SAFE');
  assert.ok(!v.reasons.includes('ASKS_PIN'));
});
test('prize with short link is dangerous', () => {
  const v = check('MESSAGE', 'Congratulations! You have won free data. Claim at http://bit.ly/abc');
  assert.equal(v.level, 'DANGEROUS');
  has(v, 'LINK_SHORTENER');
});
test('official link in a message is not penalised', () => {
  assert.equal(check('MESSAGE', 'Manage your account at https://mtn.co.rw/momo').level, 'SAFE');
});
test('plain chat is safe', () => {
  assert.equal(check('MESSAGE', 'Mwaramutse, ejo tuzahurira saa tatu').level, 'SAFE');
});
test('oversized input is truncated, not rejected', () => {
  assert.equal(check('MESSAGE', 'hello '.repeat(10_000)).level, 'SAFE');
});

test('numbers: reported number in any format', () => {
  assert.equal(check('NUMBER', '+250 780 000 001').level, 'DANGEROUS');
  assert.equal(check('NUMBER', '0780-000-001').level, 'DANGEROUS');
});
test('numbers: unlisted is UNKNOWN, never SAFE', () => assert.equal(check('NUMBER', '0788 123 456').level, 'UNKNOWN'));
test('numbers: foreign is suspicious', () => assert.equal(check('NUMBER', '+44 7700 900123').level, 'SUSPICIOUS'));
test('numbers: malformed is flagged invalid', () => {
  const v = check('NUMBER', '0711234567');
  assert.equal(v.level, 'UNKNOWN');
  has(v, 'NUMBER_INVALID');
});
test('numbers: empty registry never accuses anyone', () => {
  assert.equal(analyze('NUMBER', '0780000001').level, 'UNKNOWN');
});

test('links: official is safe', () => {
  const v = check('LINK', 'https://mtn.co.rw/momo');
  assert.equal(v.level, 'SAFE');
  assert.deepEqual(v.reasons, ['LINK_OFFICIAL']);
});
test('links: look-alike is dangerous', () => {
  const v = check('LINK', 'http://mtn.co.rw.verify-login.xyz/prize');
  assert.equal(v.level, 'DANGEROUS');
  has(v, 'LINK_LOOKALIKE');
});
test('links: user-info trick does not fake an official host', () => {
  assert.ok(['SUSPICIOUS', 'DANGEROUS'].includes(check('LINK', 'https://mtn.co.rw@evil-site.xyz/login').level));
});
test('links: ordinary site is unknown', () => assert.equal(check('LINK', 'https://example.com').level, 'UNKNOWN'));
test('links: shortener is suspicious', () => assert.equal(check('LINK', 'bit.ly/x').level, 'SUSPICIOUS'));
test('links: IP address login page is dangerous', () => assert.equal(check('LINK', 'http://192.168.1.5/login').level, 'DANGEROUS'));

test('ussd: transfer code is decoded', () => {
  const v = check('USSD', '*182*1*1*0788123456*5000#');
  assert.equal(v.level, 'DANGEROUS');
  assert.deepEqual(v.decoded, { type: 'TRANSFER', destination: '0788123456', amountRwf: 5000 });
});
test('ussd: forwarding code is decoded', () => {
  const v = check('USSD', '**21*0788123456#');
  assert.equal(v.level, 'DANGEROUS');
  assert.deepEqual(v.decoded, { type: 'FORWARD', destination: '0788123456' });
});
test('ussd: standard codes are safe', () => {
  assert.equal(check('USSD', '*182#').level, 'SAFE');
  assert.equal(check('USSD', '*#06#').level, 'SAFE');
  assert.equal(check('USSD', '*182#').decoded, null);
});
test('ussd: unknown code is suspicious; non-code is invalid', () => {
  assert.equal(check('USSD', '*123*9#').level, 'SUSPICIOUS');
  const v = check('USSD', 'hello');
  assert.equal(v.level, 'UNKNOWN');
  has(v, 'INVALID_CODE');
});

test('risk is always within 0..100', () => {
  for (const v of [
    check('MESSAGE', 'urgent pin send prize won sent by mistake return money http://bit.ly/a http://192.168.0.1/login mtn'),
    check('LINK', 'http://xn--mtn-momo.xyz/free-prize-login'),
    check('USSD', '*182*1*1*0788123456*5000#'),
  ]) assert.ok(v.risk >= 0 && v.risk <= 100);
});
