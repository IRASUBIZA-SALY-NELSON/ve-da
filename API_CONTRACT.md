# Veda Cloud API: Contract v1

Status: **v1 matches the Android app exactly as built** (`RemoteVedaApi` in `check/VedaApi.kt`).
Sections marked **PLANNED** are not implemented in the app yet and are proposals for v1.1.
Machine-readable version: [`openapi.yaml`](openapi.yaml).

## 1. Principles

1. **Thin client.** The phone captures text and shows verdicts. All judgement lives on the server.
2. **Codes, not sentences.** The server returns reason *codes*; the phone translates them into
   English, French or Kinyarwanda. The server never sends user-facing text.
3. **Additive changes only within v1.** New fields and new reason codes may appear at any time and
   the app ignores what it doesn't know. New risk levels or removed fields need `/v2`.
4. **Fail quietly in the background, loudly on request.** If a background check fails the user is
   not warned (a warning we can't back up teaches users to ignore us). If the user pressed
   "Check now", the app shows "Couldn't check right now".
5. **Don't keep what you were shown.** See section 7.

## 2. Base URL and transport

| | |
|---|---|
| Base URL | `https://api.zero.vedalabs.rw/` (set in `app/build.gradle.kts` as `API_BASE_URL`) |
| Protocol | HTTPS only, TLS 1.2+. The app forbids cleartext traffic. |
| Body | `application/json; charset=utf-8` |
| Hostname | Must stay on the zero-rated hostname agreed with MTN. |

Client timeouts (the server should answer well inside them): connect 4 s, read 5 s, whole call 8 s.
**Server latency target: p95 under 400 ms.** A check that arrives after the user has already
tapped "send" protects no one.

## 3. `POST /v1/analyze`

Checks one thing. The same endpoint serves background checks (messages seen by the notification
listener, USSD codes seen on the dial pad) and the manual **Check** tab.

### Request

```json
{
  "kind": "MESSAGE",
  "content": "You have received 50,000 RWF from John. I sent it by mistake, please return it urgently",
  "locale": "en"
}
```

| Field | Type | Rules |
|---|---|---|
| `kind` | string | One of `MESSAGE`, `NUMBER`, `LINK`, `USSD`. |
| `content` | string | 1 to 2000 characters. The app trims and truncates to 2000 before sending. Reject empty or longer. |
| `locale` | string | Two-letter language of the phone: `rw`, `fr`, `en`, or anything else (treat unknown as `en`). Only for tuning; never changes the verdict codes. |

What `content` holds per `kind`:

| `kind` | `content` is | Examples |
|---|---|---|
| `MESSAGE` | message body text only (no sender, no name) | an SMS or WhatsApp text |
| `NUMBER` | a phone number as the user typed it | `0788 123 456`, `+250 788 123 456` |
| `LINK` | a URL, with or without scheme | `bit.ly/x`, `https://mtn.co.rw/momo` |
| `USSD` | a complete dial string, whitespace already removed by the dial pad scan, but may contain spaces if typed in the Check tab | `*182*1*1*0788123456*5000#` |

### Response `200 OK`

```json
{
  "level": "DANGEROUS",
  "risk": 80,
  "reasons": ["ACCIDENTAL_DEPOSIT", "ASKS_RETURN_MONEY", "URGENCY"],
  "decoded": null
}
```

| Field | Type | Rules |
|---|---|---|
| `level` | string | `SAFE`, `UNKNOWN`, `SUSPICIOUS`, `DANGEROUS`. Required. |
| `risk` | integer | 0 to 100. Required. Clamped by the app. |
| `reasons` | string[] | Reason codes (section 4). May be empty. Order = importance; the app shows them in this order. |
| `decoded` | object or null | Only for `USSD` (section 5). |

**Meaning of `level`** (the app's behaviour in brackets):

| Level | Meaning | App behaviour |
|---|---|---|
| `SAFE` | Looked for scams and found none. | Green result. Background: silent. |
| `UNKNOWN` | Can't be sure either way. **Never use `SAFE` just because something is not in a list.** | Grey result, "Can't be sure". Background: silent. |
| `SUSPICIOUS` | Warning signs. | Amber result. Background message: heads-up notification. |
| `DANGEROUS` | Almost certainly a scam. | Red result. Background: **full-screen warning, voice and vibration**. |

For background USSD checks the app only warns on `DANGEROUS`. Return `SUSPICIOUS` for unfamiliar-
but-plausible codes so people dialling normal codes aren't interrupted.

Suggested thresholds (the reference mock uses these): `risk >= 60` is `DANGEROUS`,
`30 to 59` is `SUSPICIOUS`, below that `SAFE` if no reasons and `UNKNOWN` if only weak reasons.

### Errors

Any non-2xx is treated by the app as "check failed". Use a consistent body so humans can debug:

```json
{ "error": "invalid_request", "message": "content must be 1-2000 characters" }
```

| Status | `error` | When |
|---|---|---|
| 400 | `invalid_request` | Bad JSON, unknown `kind`, empty or oversized `content`. |
| 401 | `unauthorized` | Missing or expired token (once auth exists, section 8). |
| 429 | `rate_limited` | Too many calls. Send `Retry-After` seconds. |
| 500/503 | `unavailable` | Server trouble. |

The app does **not** retry automatically. Don't rely on retries for correctness.

## 4. Reason codes (v1)

The app knows exactly these 29 codes; unknown ones are silently dropped, so adding a code is safe
but the user won't see it until an app update ships its text.

| Code | Used for | Code | Used for |
|---|---|---|---|
| `ACCIDENTAL_DEPOSIT` | "sent by mistake" pretext | `LINK_NOT_SECURE` | `http://` not `https://` |
| `ASKS_RETURN_MONEY` | asks to send money back | `LINK_SUSPICIOUS_ENDING` | risky domain ending (.xyz...) |
| `ASKS_PIN` | asks for PIN / secret code | `LINK_IP_ADDRESS` | raw IP address host |
| `URGENCY` | pressure to hurry | `LINK_SUSPICIOUS_WORDS` | prize / free / verify... in URL |
| `PRIZE_OR_FREE_DATA` | prize, lottery, free data | `LINK_UNVERIFIED` | unknown site (no other signal) |
| `LINK_IN_MESSAGE` | message contains a link | `LINK_OFFICIAL` | official MTN/Airtel site |
| `IMPERSONATES_OPERATOR` | uses MTN/Airtel/MoMo name | `KNOWN_SCAMMER` | number in scam registry |
| `USSD_TRANSFER` | code sends money | `NUMBER_NOT_LISTED` | not in registry (not proof of safety) |
| `USSD_FORWARDING` | code forwards calls | `NUMBER_INVALID` | not a Rwandan number format |
| `UNKNOWN_CODE` | unrecognised code | `NUMBER_FOREIGN` | non-Rwandan number |
| `STANDARD_CODE` | harmless standard code | `OVERLAY_ON_MOMO` | **client-only**, never sent by server |
| `INVALID_CODE` | not USSD-shaped | `NOTHING_FOUND` | message checked, no signs |
| `LINK_SHORTENER` | bit.ly style link | `LINK_LOOKALIKE` | imitates a real brand |

`STANDARD_CODE`, `LINK_OFFICIAL` and `NOTHING_FOUND` are *reassuring*: the app shows a tick, not a
warning sign, so don't combine them with warning codes.

## 5. `decoded` (USSD only)

Reveals what a hidden code would do, so the user sees "this sends 5,000 RWF to 0788123456".

```json
{ "type": "TRANSFER", "destination": "0788123456", "amountRwf": 5000 }
```

| Field | Rules |
|---|---|
| `type` | `TRANSFER` (money leaves) or `FORWARD` (calls diverted). |
| `destination` | Rwandan mobile in local form `07XXXXXXXX`, normalised. |
| `amountRwf` | integer RWF; omit or `null` if the code has none (always omitted for `FORWARD`). |

Return `decoded: null` (or omit) when nothing can be decoded. A `FORWARD` code with no readable
number may still return `USSD_FORWARDING` with `decoded: null`; the app has wording for that.

## 6. Reference behaviours (conformance set)

The app's own unit tests pin these. A real engine can be smarter, but must not contradict them
(it may add reasons or raise the risk, never lower the level).

| `kind` | `content` | Expected `level` | Notable reasons |
|---|---|---|---|
| MESSAGE | `You have received 50,000 RWF from John. I sent it by mistake, please return it urgently` | SUSPICIOUS (verify first) | ACCIDENTAL_DEPOSIT, ASKS_RETURN_MONEY |
| MESSAGE | `Nakohereje 20000 FRW mu makosa, nyabuza uyagarure vuba` | SUSPICIOUS (verify first) | |
| MESSAGE | `J'ai envoyé 30 000 FRW par erreur, merci de les renvoyer immédiatement` | SUSPICIOUS (verify first) | |
| MESSAGE | `I sent 50,000 RWF by mistake, please return it and send your PIN to confirm` | DANGEROUS | ASKS_PIN |
| MESSAGE | `M_0_M_0: your account is blocked, send your PIN to verify` | DANGEROUS | ASKS_PIN, IMPERSONATES_OPERATOR |
| MESSAGE | `Congratulations! You have won free data. Claim at http://bit.ly/abc` | DANGEROUS | LINK_SHORTENER |
| MESSAGE | `MTN: You have received 5,000 RWF from John. New balance 12,000 RWF.` | SAFE | NOTHING_FOUND |
| MESSAGE | `Never share your PIN with anyone, not even MTN staff.` | SAFE | (must NOT return ASKS_PIN) |
| MESSAGE | `Manage your account at https://mtn.co.rw/momo` | SAFE | |
| NUMBER | `+250 780 000 001` (demo registry) | DANGEROUS | KNOWN_SCAMMER |
| NUMBER | `0788 123 456` | UNKNOWN | NUMBER_NOT_LISTED |
| NUMBER | `+44 7700 900123` | SUSPICIOUS | NUMBER_FOREIGN |
| NUMBER | `0711234567` | UNKNOWN | NUMBER_INVALID |
| LINK | `https://mtn.co.rw/momo` | SAFE | LINK_OFFICIAL |
| LINK | `http://mtn.co.rw.verify-login.xyz/prize` | DANGEROUS | LINK_LOOKALIKE |
| LINK | `https://mtn.co.rw@evil-site.xyz/login` | SUSPICIOUS or DANGEROUS | (user-info trick must not count as official) |
| LINK | `https://example.com` | UNKNOWN | LINK_UNVERIFIED |
| LINK | `bit.ly/x` | SUSPICIOUS | LINK_SHORTENER |
| USSD | `*182*1*1*0788123456*5000#` | DANGEROUS | USSD_TRANSFER, decoded TRANSFER 0788123456 / 5000 |
| USSD | `**21*0788123456#` | DANGEROUS | USSD_FORWARDING, decoded FORWARD 0788123456 |
| USSD | `*182#`, `*#06#` | SAFE | STANDARD_CODE |
| USSD | `*123*9#` | SUSPICIOUS | UNKNOWN_CODE |
| USSD | `hello` | UNKNOWN | INVALID_CODE |

The demo numbers `0780000001`, `0780000002`, `0730000003` are placeholders, not real data.

## 6a. Why a mistaken-transfer claim is only SUSPICIOUS

People really do send money to the wrong number, so "I sent it by mistake" is a **claim to verify, not
proof of a scam**. The server cannot verify it: only the phone can see whether a genuine receipt for
that amount arrived. So the server answers `SUSPICIOUS` with `ACCIDENTAL_DEPOSIT`, and the app settles
it locally against real receipts (matching receipt, no receipt, or different amount). The server
returns `DANGEROUS` only when the claim comes with other signs (PIN request, link, prize...).

The phone also produces three **client-only** reason codes that the server never sends:
`OVERLAY_ON_MOMO`, `RECEIPT_VERIFIED`, `NO_MATCHING_RECEIPT`, `RECEIPT_MISMATCH`. Sender names and receipt
details are compared on the phone and never uploaded.

## 7. Privacy and data handling (server requirements)

The app tells users: *"Checked securely. What you type is not stored."* The server must make that true.

- **Do not store `content`.** Process in memory and discard. Never write it to logs, traces,
  analytics, error reports or queues.
- If you need telemetry: log `kind`, `level`, `risk`, reason codes, latency, app version and a
  coarse time bucket only. If you need de-duplication, store a salted hash that is rotated.
- No device identifiers beyond what section 8 needs; no phone numbers of the *user*.
- Scam intelligence (new scam numbers/links) is built only from **explicit user reports**
  (section 9), never from background `content`.
- Encrypt at rest and in transit; restrict who can query anything derived from requests.
- Rwanda's personal data protection law (Law No. 058/2021) applies to financial messages. Confirm
  the legal basis, retention, any registration duty and cross-border rules with counsel *before
  launch*; this document is not legal advice.

## 8. Authentication (PLANNED, not in the app yet)

Today the app sends **no credentials**. That is acceptable only for development behind a closed
network. Before production:

1. `POST /v1/devices`: the app sends a Google **Play Integrity** token plus a random install ID;
   the server verifies it and returns a short-lived access token (e.g. 1 hour) and refresh token.
2. Every `/v1/*` call carries `Authorization: Bearer <token>`.
3. Rate limit per token and per IP (suggest 60 checks per minute per device; background checks are
   bursty but small).
4. Sideloaded / non-Play builds need a separate, rate-limited attestation path, or they get a
   stricter limit.

The client and server each need a change to ship this; the app change is small (one interceptor).

## 9. Planned endpoints (v1.1, not in the app yet)

| Method and path | Purpose |
|---|---|
| `GET /v1/health` | Uptime probe. `200 {"status":"ok"}`. No auth. |
| `POST /v1/reports` | User reports a scam: `{kind, content, note?, locale}`. Consent-based; this is the only route by which content may be retained, for the registry and for regulators (NCSA / telcos). Return `202`. |
| `POST /v1/ussd/session` | Feature-phone gateway (`*XYZ#`): telco callback in, short text out. Shape depends on the telco's USSD gateway; define once the partner is chosen. |

## 10. Versioning and change policy

- Path-versioned: `/v1/...`. Breaking change means `/v2` and both run side by side until old apps age out.
- Within v1: you may add response fields, add reason codes, tighten server rules.
- You may not: change `level` values, rename fields, or return a non-JSON body on 200.
- The app's `Accept` header is not used; always JSON.

## 11. Open decisions for the backend team

1. Exact scam-registry source and update process (who vets reports, how fast a number is listed).
2. Whether to cache verdicts for identical normalised `content` (only if the cache key is a hash and
   TTL is short).
3. Whether `UNKNOWN` for unlisted numbers is acceptable product-wise (current answer: yes, honesty
   over false reassurance).
4. Capacity planning: every SMS/WhatsApp that passes the phone's local filter becomes a call, and
   genuine MoMo receipts pass that filter. Estimate calls per user per day before sizing.
