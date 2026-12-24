// Veda detection engine. Pure functions, no I/O, so it is easy to test and to swap for a smarter
// model later. Behaviour is pinned by test/engine.test.js and the table in API_CONTRACT.md.
//
// Important product rule: a message claiming money was sent "by mistake" is NOT automatically a
// scam. It is a claim that must be checked against the user's real MoMo receipt, which only the
// phone can see. So on its own this engine rates such a claim SUSPICIOUS ("verify first"), and
// only rates it DANGEROUS when it comes with other scam signals (PIN request, link, prize...).

export const MAX_INPUT = 2000;
export const KINDS = ['MESSAGE', 'NUMBER', 'LINK', 'USSD'];

const DANGEROUS = 'DANGEROUS';
const SUSPICIOUS = 'SUSPICIOUS';
const UNKNOWN = 'UNKNOWN';
const SAFE = 'SAFE';

class Score {
  constructor() { this.points = 0; this.reasons = new Set(); }
  add(reason, pts) { if (!this.reasons.has(reason)) { this.reasons.add(reason); this.points += pts; } }
}

const levelFor = (points) => (points >= 60 ? DANGEROUS : points >= 30 ? SUSPICIOUS : SAFE);
const clampRisk = (n) => Math.min(100, Math.max(1, Math.round(n)));

// ---------------------------------------------------------------- text helpers

/** Lower-case, accents stripped, curly apostrophes straightened. */
const normalize = (s) => s.toLowerCase().normalize('NFD').replace(/\p{M}+/gu, '').replace(/[’‘]/g, "'");

const LOOKALIKE = { 0: 'o', 1: 'i', 3: 'e', 4: 'a', 5: 's', $: 's', '@': 'a' };

/** Letters only, look-alike digits mapped back (M0M0 -> momo, M_T_N -> mtn). */
const squash = (s) =>
  [...normalize(s)].map((c) => LOOKALIKE[c] ?? c).filter((c) => /\p{L}/u.test(c)).join('');

const containsAny = (text, list) => list.some((w) => text.includes(w));

// ---------------------------------------------------------------- messages

const mistakeWords = ['by mistake', 'in error', 'mistakenly', 'accidentally', 'accidental', 'wrong number', 'mu makosa', 'par erreur', 'erreur'];
const sentWords = ['sent', 'send', 'transfer', 'deposit', 'received', 'kohereje', 'koherez', 'wakiriye', 'wakira', 'envoy', 'depot', 'recu'];
const returnWords = ['send back', 'send it back', 'return', 'refund', 'reverse', 'pay back', 'give back', 'garur', 'rejeshe', 'renvoy', 'rembours', 'retourn'];
const moneyContext = /\b\d[\d,. ]{2,}\s*(?:frw|rwf|francs?|fr)\b|\b(?:frw|rwf)\s*\d|money|amafaranga|argent|\bcash\b|\bmomo\b|mobile money/;
const pinRegex = /\bpin\b/;
const pinPhrases = ["umubare w'ibanga", 'code secret', 'mot de passe', 'password', 'secret code'];
const pinActions = ['send', 'share', 'give', 'enter', 'type', 'tell', 'confirm', 'verify', 'provide', 'reply', 'kanda', 'ohereza', 'bwira', 'andika', 'donne', 'entrez', 'envoy', 'communiqu', 'fournir', 'saisir'];
// Genuine awareness messages ("never share your PIN") must not be flagged.
const pinNegations = [
  'never share', 'never give', 'never tell', 'do not share', "don't share", 'dont share', 'do not give', "don't give", 'not share your pin',
  'ntuzigere', 'ntukabwire', 'ntugasangize',
  'ne partagez jamais', 'ne communiquez jamais', 'ne donnez jamais', 'ne partagez pas', 'ne donnez pas',
];
const urgencyWords = ['urgent', 'immediately', 'right now', 'asap', 'expire', 'suspended', 'blocked', 'locked', 'deactivat', 'today only', 'last chance', 'bidatinze', 'vuba', 'maintenant', 'immediatement', 'bloque', 'suspendu', 'desactiv'];
const urgencyRegex = /within \d+ ?(?:minute|min|hour|hr|heure)/;
const prizeWords = ['you have won', 'you won', 'winner', 'prize', 'congratulation', 'free data', 'free airtime', 'claim your', 'lottery', 'jackpot', 'igihembo', 'wegukanye', 'watsinze', 'felicitations', 'vous avez gagne', 'gagnant', 'cadeau', 'gratuit'];
const urlRegex = /\b(?:https?:\/\/|www\.)\S+|\b(?:bit\.ly|tinyurl\.com|t\.co|goo\.gl|is\.gd|cutt\.ly|rb\.gy|shorturl\.at|ow\.ly|tiny\.cc)\/\S+/gi;
const operatorNames = ['mtn', 'momo', 'airtel', 'mobilemoney'];

function asksForPin(n) {
  if (containsAny(n, pinNegations)) return false;
  const mentionsPin = pinRegex.test(n) || containsAny(n, pinPhrases);
  return mentionsPin && containsAny(n, pinActions);
}

function message(text) {
  const n = normalize(text);
  const s = new Score();

  // A claim of a mistaken transfer, a request to send it back and some hurry: together these are
  // worth a careful look but are not proof of a scam (see the header comment).
  if (containsAny(n, mistakeWords) && containsAny(n, sentWords)) s.add('ACCIDENTAL_DEPOSIT', 20);
  if (containsAny(n, returnWords) && moneyContext.test(n)) s.add('ASKS_RETURN_MONEY', 20);
  if (asksForPin(n)) s.add('ASKS_PIN', 45);
  if (containsAny(n, urgencyWords) || urgencyRegex.test(n)) s.add('URGENCY', 10);
  if (containsAny(n, prizeWords)) s.add('PRIZE_OR_FREE_DATA', 30);

  let linkPoints = 0;
  for (const url of [...text.matchAll(urlRegex)].map((m) => m[0]).slice(0, 3)) {
    const r = analyzeLink(url);
    if (r.official) continue;
    s.add('LINK_IN_MESSAGE', 15);
    r.score.reasons.forEach((x) => s.reasons.add(x));
    linkPoints = Math.max(linkPoints, r.score.points);
  }
  s.points += Math.min(linkPoints, 50);

  // Using an operator's name only matters when something else already looks wrong.
  if (s.points >= 15 && operatorNames.some((o) => squash(text).includes(o))) s.add('IMPERSONATES_OPERATOR', 15);

  if (s.reasons.size === 0) return { level: SAFE, risk: 3, reasons: ['NOTHING_FOUND'], decoded: null };
  let level = levelFor(s.points);
  if (level === SAFE) level = UNKNOWN;
  return { level, risk: clampRisk(s.points), reasons: [...s.reasons], decoded: null };
}

// ---------------------------------------------------------------- numbers

// Rwandan mobile: optional +250/250/0, then 7[2389] and 7 more digits.
const phoneRegex = /^(?:\+?250|0)?(7[2389]\d{7})$/;

function number(input, registry) {
  const cleaned = [...input].filter((c) => /[0-9+]/.test(c)).join('');
  const m = phoneRegex.exec(cleaned);
  if (!m) {
    const foreign = cleaned.startsWith('+') && !cleaned.startsWith('+250') && cleaned.length >= 8;
    return foreign
      ? { level: SUSPICIOUS, risk: 40, reasons: ['NUMBER_FOREIGN', 'NUMBER_NOT_LISTED'], decoded: null }
      : { level: UNKNOWN, risk: 30, reasons: ['NUMBER_INVALID'], decoded: null };
  }
  const local = '0' + m[1];
  if (registry.has(local)) return { level: DANGEROUS, risk: 95, reasons: ['KNOWN_SCAMMER'], decoded: null };
  // Absence from a list is not proof of safety: UNKNOWN, never SAFE.
  return { level: UNKNOWN, risk: 20, reasons: ['NUMBER_NOT_LISTED'], decoded: null };
}

// ---------------------------------------------------------------- links

const officialHosts = ['mtn.co.rw', 'mtn.com', 'airtel.rw', 'airtel.africa'];
const shorteners = new Set(['bit.ly', 'tinyurl.com', 't.co', 'goo.gl', 'is.gd', 'cutt.ly', 'rb.gy', 'shorturl.at', 'ow.ly', 'tiny.cc']);
const riskyEndings = new Set(['xyz', 'top', 'click', 'link', 'gq', 'tk', 'ml', 'cf', 'ga', 'work', 'icu', 'support', 'site', 'online', 'live', 'buzz', 'rest']);
const ipHost = /^\d{1,3}(?:\.\d{1,3}){3}$/;
const urlWords = /prize|winner|free|claim|verify|secure|update|login|bonus|reward|cashback|gift/;

/** Host of a URL, ignoring user-info tricks like `mtn.co.rw@evil.com`. Null if unusable. */
function hostOf(url) {
  let rest = url.includes('://') ? url.slice(url.indexOf('://') + 3) : url;
  rest = rest.split('/')[0].split('?')[0].split('#')[0];
  rest = rest.slice(rest.lastIndexOf('@') + 1).split(':')[0];
  let host = rest.toLowerCase();
  if (host.startsWith('www.')) host = host.slice(4);
  host = host.replace(/^\.+|\.+$/g, '');
  const valid = host.length > 0 && host.includes('.') && /^[\p{L}\p{N}._-]+$/u.test(host);
  return valid ? host : null;
}

function analyzeLink(raw) {
  const url = raw.trim().replace(/[.,)!?;]+$/, '');
  const s = new Score();
  const host = hostOf(url);
  if (!host) return { score: s, official: false };

  if (/^http:\/\//i.test(url)) s.add('LINK_NOT_SECURE', 15);

  const official = officialHosts.some((d) => host === d || host.endsWith('.' + d));
  if (official) return { score: s, official: true };

  if (shorteners.has(host)) s.add('LINK_SHORTENER', 35);
  if (ipHost.test(host)) s.add('LINK_IP_ADDRESS', 40);
  if (host.includes('xn--')) s.add('LINK_LOOKALIKE', 40);
  if (operatorNames.some((o) => squash(host).includes(o))) s.add('LINK_LOOKALIKE', 45);
  if (riskyEndings.has(host.slice(host.lastIndexOf('.') + 1))) s.add('LINK_SUSPICIOUS_ENDING', 25);
  const afterScheme = url.toLowerCase().includes('://') ? url.toLowerCase().slice(url.indexOf('://') + 3) : url.toLowerCase();
  if (urlWords.test(afterScheme)) s.add('LINK_SUSPICIOUS_WORDS', 20);
  return { score: s, official: false };
}

function link(input) {
  const r = analyzeLink(input);
  if (r.official && r.score.reasons.size === 0) return { level: SAFE, risk: 5, reasons: ['LINK_OFFICIAL'], decoded: null };
  if (r.score.reasons.size === 0) return { level: UNKNOWN, risk: 25, reasons: ['LINK_UNVERIFIED'], decoded: null };
  let level = levelFor(r.score.points);
  if (level === SAFE) level = UNKNOWN;
  return { level, risk: clampRisk(r.score.points), reasons: [...r.score.reasons], decoded: null };
}

// ---------------------------------------------------------------- USSD

const ussdShape = /^[*#][0-9*#+]*#$/;
// *21* / **21* (forward all), 61/62/67 (forward when unanswered/unreachable/busy), 002/004.
const forwardRegex = /^\*{1,2}(?:21|61|62|67|004|002)\*/;

function ussd(input) {
  const code = input.replace(/\s+/g, '');
  if (!ussdShape.test(code)) return { level: UNKNOWN, risk: 30, reasons: ['INVALID_CODE'], decoded: null };
  // *#...# codes are read-only queries (e.g. *#06# shows the phone's IMEI).
  if (code.startsWith('*#')) return { level: SAFE, risk: 3, reasons: ['STANDARD_CODE'], decoded: null };

  const tokens = code.replace(/#+$/, '').split('*');
  const phoneIdx = tokens.findIndex((t) => phoneRegex.test(t));
  const destination = phoneIdx >= 0 ? '0' + phoneRegex.exec(tokens[phoneIdx])[1] : null;

  if (forwardRegex.test(code)) {
    return { level: DANGEROUS, risk: 90, reasons: ['USSD_FORWARDING'], decoded: destination ? { type: 'FORWARD', destination } : null };
  }
  if (tokens[1] === '182') {
    if (destination) {
      const next = tokens[phoneIdx + 1];
      const amountRwf = next && /^\d{2,9}$/.test(next) ? Number(next) : null;
      return { level: DANGEROUS, risk: 75, reasons: ['USSD_TRANSFER'], decoded: { type: 'TRANSFER', destination, amountRwf } };
    }
    if (code === '*182#') return { level: SAFE, risk: 5, reasons: ['STANDARD_CODE'], decoded: null };
  }
  return { level: SUSPICIOUS, risk: 40, reasons: ['UNKNOWN_CODE'], decoded: null };
}

// ---------------------------------------------------------------- entry point

/** @param registry Set of reported numbers in local form (07XXXXXXXX). */
export function analyze(kind, content, { registry = new Set() } = {}) {
  const input = content.trim().slice(0, MAX_INPUT);
  switch (kind) {
    case 'MESSAGE': return message(input);
    case 'NUMBER': return number(input, registry);
    case 'LINK': return link(input);
    case 'USSD': return ussd(input);
    default: throw new Error(`unknown kind ${kind}`);
  }
}
