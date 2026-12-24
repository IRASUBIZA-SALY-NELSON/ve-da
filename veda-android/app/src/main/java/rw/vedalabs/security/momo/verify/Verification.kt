package rw.vedalabs.security.momo.verify

/** Why a receipt-looking message can't be trusted. Short on purpose: the user reads these. */
enum class Problem { SENDER_NOT_OFFICIAL, WRONG_CHANNEL, NO_TX_ID, CONTAINS_LINK, ASKS_PIN }

object ReceiptVerifier {
    /**
     * Checks a message that looks like a MoMo receipt. Returns the problems found (empty means it
     * checks out). [scanFlags] carries what the cloud scan found (links, PIN requests).
     */
    fun problems(
        receipt: ParsedReceipt,
        viaSms: Boolean,
        sender: String?,
        hasLink: Boolean,
        asksPin: Boolean,
    ): List<Problem> = buildList {
        if (!viaSms) add(Problem.WRONG_CHANNEL) else if (!OfficialSenders.isOfficial(sender)) add(Problem.SENDER_NOT_OFFICIAL)
        if (receipt.txId == null) add(Problem.NO_TX_ID)
        if (hasLink) add(Problem.CONTAINS_LINK)
        if (asksPin) add(Problem.ASKS_PIN)
    }
}

/** Outcome of checking "I sent you money by mistake" against receipts that really arrived. */
sealed interface ClaimResult {
    /** A genuine receipt for the claimed amount arrived. [nameDiffers]: it came from someone else. */
    data class Verified(val receipt: ParsedReceipt, val atMillis: Long, val nameDiffers: Boolean) : ClaimResult

    /** Recent receipts exist, but none for the claimed amount. */
    data class AmountDiffers(val receiptAmount: Long, val claimedAmount: Long) : ClaimResult

    /** No matching receipt at all: the money may never have arrived. */
    data class NoReceipt(val claimedAmount: Long?) : ClaimResult
}

object ClaimChecker {
    /** @param senderTitle who the claim came from (contact name or number), compared locally only. */
    fun check(claimedAmount: Long?, senderTitle: String?, store: ReceiptStore, nowMillis: Long): ClaimResult {
        val recent = store.recent(nowMillis)
        if (claimedAmount == null) return ClaimResult.NoReceipt(null)
        val match = recent.firstOrNull { it.receipt.amount == claimedAmount }
        if (match != null) {
            val same = sameParty(senderTitle, match.receipt)
            return ClaimResult.Verified(match.receipt, match.atMillis, nameDiffers = same == false)
        }
        return recent.firstOrNull()
            ?.let { ClaimResult.AmountDiffers(it.receipt.amount, claimedAmount) }
            ?: ClaimResult.NoReceipt(claimedAmount)
    }

    /** true / false when both sides are known, null when we can't tell (never guess an accusation). */
    internal fun sameParty(title: String?, receipt: ParsedReceipt): Boolean? {
        if (title.isNullOrBlank()) return null
        val titleDigits = title.filter(Char::isDigit)
        if (titleDigits.length >= 9 && receipt.counterpartyNumber != null) {
            return titleDigits.takeLast(9) == receipt.counterpartyNumber.filter(Char::isDigit).takeLast(9)
        }
        val name = receipt.counterpartyName ?: return null
        fun tokens(s: String) = normalize(s).split(Regex("[^a-z]+")).filter { it.length >= 3 }.toSet()
        val a = tokens(title)
        val b = tokens(name)
        if (a.isEmpty() || b.isEmpty()) return null
        return a.intersect(b).isNotEmpty()
    }
}
