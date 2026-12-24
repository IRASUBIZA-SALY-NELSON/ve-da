package rw.vedalabs.security.momo.verify

/**
 * Sender ids that genuine receipts come from. "M-Money" is CONFIRMED (every MTN MoMo receipt on a real
 * phone, 2026-11); the Airtel ids are still guesses. Caveat that no list can fix: SMS sender ids can be spoofed, so
 * "official sender" is evidence, never proof. Only the account balance is proof.
 */
object OfficialSenders {
    private val ids = setOf("mtn", "momo", "mtnmomo", "mtnmobilemoney", "mobilemoney", "mmoney", "mtnrw", "airtel", "airtelmoney", "airtelrw")

    fun isOfficial(sender: String?): Boolean =
        sender != null && sender.lowercase().filter { it.isLetterOrDigit() } in ids
}
