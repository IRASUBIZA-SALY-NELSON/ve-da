package rw.vedalabs.security.momo.verify

import java.text.Normalizer

/** Lower-case, accents removed, so "Reçu" and "recu" match. */
internal fun normalize(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace('’', '\'')

/** Whole-number value of "50,000", "50 000" or "50.000". */
internal fun parseMoney(raw: String): Long? = raw.filter(Char::isDigit).takeIf { it.isNotEmpty() && it.length <= 12 }?.toLongOrNull()
