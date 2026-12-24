# Recorded voice warnings

Veda speaks its full-screen warning aloud. For each language it looks, in order, for:

1. a recorded clip in `app/src/main/res/raw/` named `warning_<language code>` (`.ogg` recommended)
2. the phone's text-to-speech voice, if it supports that language
3. a plain alarm tone

Kinyarwanda is rarely supported by phone text-to-speech, so **a recorded clip is the only good
option for Kinyarwanda**. A calm, human, trusted voice also works better than a robot in a
frightening moment.

| File to add                | Language    | Say (about 5 seconds, calm but firm)                                                         |
|----------------------------|-------------|----------------------------------------------------------------------------------------------|
| `res/raw/warning_rw.ogg`   | Kinyarwanda | Hagarara! Ibi bisa n'uburiganya. Ntiwohereze amafaranga kandi ntusangize PIN yawe.           |
| `res/raw/warning_fr.ogg`   | French      | Stop ! Cela ressemble à une arnaque. N'envoyez pas d'argent et ne partagez pas votre PIN.    |
| `res/raw/warning_en.ogg`   | English     | Stop! This looks like a scam. Do not send money and do not share your PIN.                   |

Notes
- Have a native Kinyarwanda speaker review the wording before recording; the text above was
  written by an AI and has not been checked by one.
- No code change is needed: drop the files in and rebuild.
- Keep each clip under 8 seconds; the warning can be replayed with one tap.
