package rw.vedalabs.security.momo.verify

/**
 * Short-lived memory of genuine receipts, kept in RAM only: never written to disk, gone when the
 * process ends, and forgotten after [ttlMillis] regardless. It exists to answer one question:
 * "did the money this person talks about really arrive?"
 */
class ReceiptStore(private val ttlMillis: Long = 48L * 60 * 60 * 1000, private val capacity: Int = 30) {
    data class Entry(val receipt: ParsedReceipt, val atMillis: Long)

    private val entries = ArrayDeque<Entry>()

    @Synchronized
    fun add(receipt: ParsedReceipt, nowMillis: Long) {
        // The same receipt can be seen twice (SMS notification updated); keep one copy.
        entries.removeAll { it.receipt.txId != null && it.receipt.txId == receipt.txId }
        entries.addFirst(Entry(receipt, nowMillis))
        while (entries.size > capacity) entries.removeLast()
    }

    /** Newest first, only entries still within their lifetime. */
    @Synchronized
    fun recent(nowMillis: Long): List<Entry> {
        entries.removeAll { nowMillis - it.atMillis > ttlMillis }
        return entries.toList()
    }
}
