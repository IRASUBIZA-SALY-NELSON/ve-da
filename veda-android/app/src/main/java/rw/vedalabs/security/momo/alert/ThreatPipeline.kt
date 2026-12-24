package rw.vedalabs.security.momo.alert

import android.content.Context
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import rw.vedalabs.security.momo.R
import rw.vedalabs.security.momo.check.CheckKind
import rw.vedalabs.security.momo.check.MAX_INPUT
import rw.vedalabs.security.momo.check.ReasonCode
import rw.vedalabs.security.momo.check.RiskLevel
import rw.vedalabs.security.momo.check.VedaApi
import rw.vedalabs.security.momo.check.VedaApis
import rw.vedalabs.security.momo.check.Verdict
import rw.vedalabs.security.momo.data.ActivityLog
import rw.vedalabs.security.momo.data.Store
import rw.vedalabs.security.momo.verify.ClaimChecker
import rw.vedalabs.security.momo.verify.ClaimResult
import rw.vedalabs.security.momo.verify.ParsedReceipt
import rw.vedalabs.security.momo.verify.Problem
import rw.vedalabs.security.momo.verify.ReceiptParser
import rw.vedalabs.security.momo.verify.ReceiptStore
import rw.vedalabs.security.momo.verify.ReceiptVerifier

/**
 * Single path from "something was seen" to "the user was told". The system services only hand
 * over what they saw; deciding, de-duplicating, logging and warning all happen here.
 *
 * What it remembers: a hash of recent texts (to avoid warning twice) and the amounts of genuine
 * receipts, in memory only and briefly (see [ReceiptStore]). Never message text, never on disk.
 */
object ThreatPipeline {
    private const val REPEAT_WINDOW_MS = 10 * 60_000L
    private const val OVERLAY_COOLDOWN_MS = 5 * 60_000L
    private const val MAX_REMEMBERED = 100

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val api: VedaApi by lazy { VedaApis.default() }
    private val seen = LinkedHashMap<Int, Long>()
    private val receipts = ReceiptStore()

    /**
     * A notification text from SMS / WhatsApp / Telegram.
     * @param sender contact name or SMS sender id; used only for on-phone checks, never uploaded.
     */
    fun onMessage(context: Context, source: AlertSource, text: String, sender: String? = null) {
        if (!isWatching(source)) return
        val app = context.applicationContext

        // 1. Does it look like a MoMo receipt? Then the question is: is it a real one?
        val receipt = ReceiptParser.parse(text)
        if (receipt != null) {
            if (!isRepeat(text.hashCode(), REPEAT_WINDOW_MS)) checkReceipt(app, source, text, sender, receipt)
            return
        }

        // MoMo's own "you sent / you paid" notices carry names and balances: nothing to judge, nothing to upload.
        if (ReceiptParser.isOutgoingNotice(text) && !ReceiptParser.hasLink(text)) return

        // 2. Anything else about money, links or PINs goes to the cloud engine.
        if (!Triage.worthChecking(text) || isRepeat(text.hashCode(), REPEAT_WINDOW_MS)) return
        scope.launch {
            api.check(CheckKind.MESSAGE, text.take(MAX_INPUT)).onSuccess { verdict ->
                if (verdict.level.ordinal < RiskLevel.SUSPICIOUS.ordinal) return@onSuccess
                // "I sent it by mistake" is only a claim. Settle it against the real receipts rather
                // than shouting "scam" (unless other danger signs, like a PIN request, are present).
                if (ReasonCode.ACCIDENTAL_DEPOSIT in verdict.reasons && verdict.level != RiskLevel.DANGEROUS) {
                    checkClaim(app, source, text, sender)
                } else {
                    handle(app, Alert(source, verdict, Evidence(CheckKind.MESSAGE, text.take(MAX_INPUT))))
                }
            }
            // A failed check stays silent: a warning we can't back up would only teach users to ignore us.
        }
    }

    /**
     * A complete USSD code typed on the dial pad. Only a dangerous one (money transfer, call
     * forwarding) warns: people dial harmless unknown codes (balance, bundles) all the time.
     */
    fun onUssd(context: Context, code: String) {
        if (!isWatching(AlertSource.DIALER)) return
        if (isRepeat(code.hashCode(), REPEAT_WINDOW_MS)) return
        val app = context.applicationContext
        scope.launch {
            api.check(CheckKind.USSD, code.take(MAX_INPUT)).onSuccess { verdict ->
                if (verdict.level == RiskLevel.DANGEROUS) handle(app, Alert(AlertSource.DIALER, verdict, Evidence(CheckKind.USSD, code.take(MAX_INPUT))))
            }
        }
    }

    /** The user tapped "Report this scam" on a red warning. */
    suspend fun report(evidence: Evidence): Boolean = api.report(evidence.kind, evidence.text).isSuccess

    /** Another app is drawing over the mobile-money app. */
    fun onOverlay(context: Context, overlayPackage: String) {
        if (!isWatching(AlertSource.MOMO_APP)) return
        if (isRepeat(("overlay:$overlayPackage").hashCode(), OVERLAY_COOLDOWN_MS)) return
        val verdict = Verdict(RiskLevel.SUSPICIOUS, 60, listOf(ReasonCode.OVERLAY_ON_MOMO))
        handle(context.applicationContext, Alert(AlertSource.MOMO_APP, verdict))
    }

    // ------------------------------------------------------------------ real receipt or not?

    private fun checkReceipt(app: Context, source: AlertSource, text: String, sender: String?, receipt: ParsedReceipt) {
        scope.launch {
            // Links and PIN requests are looked for on the phone: a receipt (names, balance) is never uploaded.
            val problems = ReceiptVerifier.problems(
                receipt = receipt,
                viaSms = source == AlertSource.SMS,
                sender = sender,
                hasLink = ReceiptParser.hasLink(text),
                asksPin = ReceiptParser.asksPin(text),
            )
            val nf = NumberFormat.getInstance()
            if (problems.isEmpty()) {
                receipts.add(receipt, System.currentTimeMillis())
                tell(
                    app, source, RiskLevel.SAFE, ReasonCode.RECEIPT_VERIFIED,
                    title = app.getString(R.string.insight_verified_title),
                    body = app.getString(R.string.insight_verified_body, nf.format(receipt.amount), whoFrom(app, receipt)),
                )
            } else {
                val serious = problems.any { it == Problem.SENDER_NOT_OFFICIAL || it == Problem.WRONG_CHANNEL || it == Problem.ASKS_PIN }
                tell(
                    app, source, if (serious) RiskLevel.DANGEROUS else RiskLevel.SUSPICIOUS, ReasonCode.RECEIPT_MISMATCH,
                    title = app.getString(R.string.insight_mismatch_title),
                    body = app.getString(R.string.insight_mismatch_body, problems.take(3).joinToString("; ") { app.getString(it.label()) }),
                )
            }
        }
    }

    // ------------------------------------------------------------------ "I sent it by mistake"

    private fun checkClaim(app: Context, source: AlertSource, text: String, sender: String?) {
        val now = System.currentTimeMillis()
        val nf = NumberFormat.getInstance()
        when (val result = ClaimChecker.check(ReceiptParser.firstAmount(text), sender, receipts, now)) {
            is ClaimResult.Verified -> {
                val r = result.receipt
                var body = app.getString(
                    R.string.insight_claim_ok_body, nf.format(r.amount), whoFrom(app, r),
                    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(result.atMillis)),
                )
                if (result.nameDiffers) {
                    body += " " + app.getString(R.string.insight_claim_name_note, r.counterpartyName ?: r.counterpartyNumber.orEmpty(), sender.orEmpty())
                }
                tell(
                    app, source,
                    if (result.nameDiffers) RiskLevel.SUSPICIOUS else RiskLevel.UNKNOWN,
                    if (result.nameDiffers) ReasonCode.RECEIPT_MISMATCH else ReasonCode.RECEIPT_VERIFIED,
                    title = app.getString(R.string.insight_claim_ok_title), body = body,
                )
            }
            is ClaimResult.AmountDiffers -> tell(
                app, source, RiskLevel.SUSPICIOUS, ReasonCode.RECEIPT_MISMATCH,
                title = app.getString(R.string.insight_claim_diff_title),
                body = app.getString(R.string.insight_claim_diff_body, nf.format(result.receiptAmount), nf.format(result.claimedAmount)),
            )
            is ClaimResult.NoReceipt -> tell(
                app, source, RiskLevel.SUSPICIOUS, ReasonCode.NO_MATCHING_RECEIPT,
                title = app.getString(R.string.insight_claim_none_title),
                body = result.claimedAmount?.let { app.getString(R.string.insight_claim_none_body, nf.format(it)) }
                    ?: app.getString(R.string.insight_claim_none_body_noamount),
            )
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun whoFrom(app: Context, r: ParsedReceipt): String =
        (r.counterpartyName ?: r.counterpartyNumber)?.let { " " + app.getString(R.string.insight_from, it) }.orEmpty()

    /** Records an outcome in the history and shows it as a notification (no full-screen takeover). */
    private fun tell(app: Context, source: AlertSource, level: RiskLevel, reason: ReasonCode, title: String, body: String) {
        val risk = when (level) { RiskLevel.SAFE -> 3; RiskLevel.UNKNOWN -> 30; RiskLevel.SUSPICIOUS -> 50; RiskLevel.DANGEROUS -> 80 }
        ActivityLog.add(Alert(source, Verdict(level, risk, listOf(reason))))
        AlertNotifier.postText(app, title, body)
    }

    private fun Problem.label(): Int = when (this) {
        Problem.SENDER_NOT_OFFICIAL -> R.string.mm_sender
        Problem.WRONG_CHANNEL -> R.string.mm_channel
        Problem.NO_TX_ID -> R.string.mm_txid
        Problem.CONTAINS_LINK -> R.string.mm_link
        Problem.ASKS_PIN -> R.string.mm_pin
    }

    /** The master switch, then the per-source switch, both from the user's Settings. */
    private fun isWatching(source: AlertSource): Boolean {
        val s = Store.settings.value
        if (!s.protectionOn) return false
        return when (source) {
            AlertSource.SMS -> s.watchSms
            AlertSource.WHATSAPP -> s.watchWhatsapp
            AlertSource.TELEGRAM -> s.watchTelegram
            AlertSource.DIALER -> s.watchDialer
            AlertSource.MOMO_APP -> s.watchOverlay
        }
    }

    private fun handle(context: Context, alert: Alert) {
        ActivityLog.add(alert)
        AlertPresenter.present(context, alert)
    }

    private fun isRepeat(key: Int, windowMs: Long): Boolean = synchronized(seen) {
        val now = System.currentTimeMillis()
        seen.entries.removeAll { now - it.value > maxOf(windowMs, REPEAT_WINDOW_MS) }
        while (seen.size >= MAX_REMEMBERED) seen.remove(seen.keys.first())
        val last = seen[key]
        seen[key] = now
        last != null && now - last < windowMs
    }
}
