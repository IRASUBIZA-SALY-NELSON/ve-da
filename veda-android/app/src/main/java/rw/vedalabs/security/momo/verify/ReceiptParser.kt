package rw.vedalabs.security.momo.verify

/** The facts in a MoMo "you have received money" message. Held in memory only, briefly. */
data class ParsedReceipt(
    val amount: Long,
    val counterpartyName: String?,
    val counterpartyNumber: String?,
    val txId: String?,
    val balance: Long?,
)

/**
 * Reads the amount, sender, transaction id and balance out of a receipt message.
 *
 * Written against real MTN MoMo messages (sender "M-Money"): "You have received 7000 RWF from NAME
 * (*********840) at <time> . Balance:8230 RWF. FT Id: 31637915880." The French and Kinyarwanda
 * patterns are still general guesses: no real samples yet.
 */
object ReceiptParser {
    private val receivedWords = listOf("you have received", "you received", "received", "vous avez recu", "recu", "wakiriye", "wohererejwe", "yakiriwe")
    private const val MONEY = """(\d{1,3}(?:[ ,.]\d{3})+|\d+)(?:[.,]\d{1,2})?"""
    private val amountWithCurrency = Regex("$MONEY\\s*(?:rwf|frw)")
    private val balanceRx = Regex("(?:new balance|balance|solde|konti)\\D{0,15}$MONEY")
    private val txIdRx = Regex("""\b(?:financial transaction|transaction|trans|txn|tx|ft)\s*(?:id|no|number)?\s*[:#]?\s*(\d{6,})""")
    private val numberRx = Regex("""(?:\+?250|0)(7[2389]\d{7})""")
    private val nameRx = Regex(
        """(?:from|de|kuri|avuye kuri)\s+([A-Za-zÀ-ÿ'\- ]{2,40}?)(?=\s*\(|\s+(?:on|at|le|ku|saa)\b|\s+\d|[.,]|$)""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * A receipt needs an amount PLUS a transaction id or balance. Chat such as "I received 5,000
     * thanks" has neither, so it is never mistaken for a receipt.
     */
    fun parse(text: String): ParsedReceipt? {
        val n = normalize(text)
        val start = receivedWords.mapNotNull { w -> n.indexOf(w).takeIf { it >= 0 } }.minOrNull() ?: return null
        val amount = amountWithCurrency.find(n, start)?.groupValues?.get(1)?.let(::parseMoney) ?: return null
        val txId = txIdRx.find(n)?.groupValues?.get(1)
        val balance = balanceRx.find(n)?.groupValues?.get(1)?.let(::parseMoney)
        if (txId == null && balance == null) return null
        val number = numberRx.find(text)?.groupValues?.get(1)?.let { "0$it" }
        val name = nameRx.find(text)?.groupValues?.get(1)?.trim()?.takeIf { it.length >= 2 }
        return ParsedReceipt(amount, name, number, txId, balance)
    }

    private val outgoingWords = listOf("transferred to", "your payment of", "a transaction of", "you have sent", "vous avez envoye", "wohereje")
    private val linkRx = Regex("""https?://|\bwww\.|\b[a-z0-9-]+\.(?:xyz|top|click|link|ly|gl|me)/""")
    private val pinRx = Regex("""\bpin\b|umubare w'ibanga|code secret|mot de passe""")

    /**
     * MoMo's own "you sent / you paid" notices ("500 RWF transferred to NAME ... Balance: 790RWF").
     * They are bookkeeping, not a trust question, so they are neither uploaded nor judged.
     */
    fun isOutgoingNotice(text: String): Boolean {
        val n = normalize(text)
        return outgoingWords.any { it in n } && amountWithCurrency.containsMatchIn(n) && balanceRx.containsMatchIn(n)
    }

    /** On-phone checks, so a receipt's names and balance never need to leave the phone. */
    fun hasLink(text: String): Boolean = linkRx.containsMatchIn(normalize(text))
    fun asksPin(text: String): Boolean = pinRx.containsMatchIn(normalize(text))

    /** First amount written with a currency (RWF/FRW) anywhere in the text, e.g. a claimed transfer. */
    fun firstAmount(text: String): Long? =
        amountWithCurrency.find(normalize(text))?.groupValues?.get(1)?.let(::parseMoney)
}
