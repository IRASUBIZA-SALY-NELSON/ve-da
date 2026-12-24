package rw.vedalabs.security.momo.check

/** What the user wants to verify. */
enum class CheckKind { MESSAGE, NUMBER, LINK, USSD }

/** SAFE: nothing wrong found. UNKNOWN: can't be sure either way. */
enum class RiskLevel { SAFE, UNKNOWN, SUSPICIOUS, DANGEROUS }

/**
 * Why a verdict was reached. Codes (not sentences) cross the API boundary so the phone can show
 * them in the user's own language.
 */
enum class ReasonCode {
    ACCIDENTAL_DEPOSIT, ASKS_RETURN_MONEY, ASKS_PIN, URGENCY, PRIZE_OR_FREE_DATA,
    LINK_IN_MESSAGE, IMPERSONATES_OPERATOR,
    USSD_TRANSFER, USSD_FORWARDING, UNKNOWN_CODE, STANDARD_CODE, INVALID_CODE,
    LINK_SHORTENER, LINK_LOOKALIKE, LINK_NOT_SECURE, LINK_SUSPICIOUS_ENDING, LINK_IP_ADDRESS,
    LINK_SUSPICIOUS_WORDS, LINK_UNVERIFIED, LINK_OFFICIAL,
    KNOWN_SCAMMER, NUMBER_NOT_LISTED, NUMBER_INVALID, NUMBER_FOREIGN,
    OVERLAY_ON_MOMO,
    // Client-only: produced on the phone by checking real receipts; the server never sends these.
    RECEIPT_VERIFIED, NO_MATCHING_RECEIPT, RECEIPT_MISMATCH,
    NOTHING_FOUND,
}

enum class DecodedType { TRANSFER, FORWARD }

/** What a USSD code would really do, decoded from the hidden string. */
data class Decoded(val type: DecodedType, val destination: String, val amountRwf: Long? = null)

data class Verdict(
    val level: RiskLevel,
    /** 0 (nothing wrong) to 100 (certain scam). */
    val risk: Int,
    val reasons: List<ReasonCode>,
    val decoded: Decoded? = null,
)

/** Hard cap on what we analyse or send; scams are short and this bounds cost and abuse. */
const val MAX_INPUT = 2000
