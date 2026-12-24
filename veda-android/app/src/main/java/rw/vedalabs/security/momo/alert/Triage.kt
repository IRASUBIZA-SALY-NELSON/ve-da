package rw.vedalabs.security.momo.alert

/**
 * Cheap on-phone filter run before anything is sent for analysis. Ordinary chat ("see you at
 * 5") never leaves the phone; only text that mentions money, links, PINs or the usual scam
 * vocabulary is worth a check. Pure Kotlin so it can be unit-tested.
 */
object Triage {
    private const val MIN_LENGTH = 10

    private val signals = Regex(
        """(?ix)
        \d[\d,.\ ]*\s*(?:frw|rwf|francs?)\b | \b(?:frw|rwf)\s*\d |
        https?:// | \bwww\. | \b[a-z0-9-]+\.(?:xyz|top|click|link|ly|gl|me)/ |
        \bpin\b | \bmomo\b | \bmtn\b | \bairtel\b |
        \bwon\b | \bwinner\b | prize | free\ data | lottery |
        by\ mistake | in\ error | mistakenly | mu\ makosa | par\ erreur |
        igihembo | umubare\ w'ibanga | code\ secret | gagn |
        refund | rembours | renvoy | garur |
        verify | blocked | suspended | bloqu | suspendu
        """
    )

    fun worthChecking(text: String): Boolean {
        val t = text.trim()
        if (t.length < MIN_LENGTH) return false
        return signals.containsMatchIn(t.replace('’', '\''))
    }
}
