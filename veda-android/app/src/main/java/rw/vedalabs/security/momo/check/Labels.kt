package rw.vedalabs.security.momo.check

import androidx.annotation.StringRes
import rw.vedalabs.security.momo.R

@StringRes
fun RiskLevel.titleRes(): Int = when (this) {
    RiskLevel.SAFE -> R.string.level_safe
    RiskLevel.UNKNOWN -> R.string.level_unknown
    RiskLevel.SUSPICIOUS -> R.string.level_suspicious
    RiskLevel.DANGEROUS -> R.string.level_dangerous
}

@StringRes
fun RiskLevel.adviceRes(): Int = when (this) {
    RiskLevel.SAFE -> R.string.advice_safe
    RiskLevel.UNKNOWN -> R.string.advice_unknown
    RiskLevel.SUSPICIOUS -> R.string.advice_suspicious
    RiskLevel.DANGEROUS -> R.string.advice_dangerous
}

/** Reasons that reassure rather than warn get a tick instead of a warning sign. */
fun ReasonCode.isReassuring(): Boolean =
    this == ReasonCode.NOTHING_FOUND || this == ReasonCode.LINK_OFFICIAL || this == ReasonCode.STANDARD_CODE ||
        this == ReasonCode.RECEIPT_VERIFIED

@StringRes
fun ReasonCode.labelRes(): Int = when (this) {
    ReasonCode.ACCIDENTAL_DEPOSIT -> R.string.reason_accidental_deposit
    ReasonCode.ASKS_RETURN_MONEY -> R.string.reason_asks_return
    ReasonCode.ASKS_PIN -> R.string.reason_asks_pin
    ReasonCode.URGENCY -> R.string.reason_urgency
    ReasonCode.PRIZE_OR_FREE_DATA -> R.string.reason_prize
    ReasonCode.LINK_IN_MESSAGE -> R.string.reason_link_in_message
    ReasonCode.IMPERSONATES_OPERATOR -> R.string.reason_impersonates
    ReasonCode.USSD_TRANSFER -> R.string.reason_ussd_transfer
    ReasonCode.USSD_FORWARDING -> R.string.reason_ussd_forwarding
    ReasonCode.UNKNOWN_CODE -> R.string.reason_unknown_code
    ReasonCode.STANDARD_CODE -> R.string.reason_standard_code
    ReasonCode.INVALID_CODE -> R.string.reason_invalid_code
    ReasonCode.LINK_SHORTENER -> R.string.reason_link_shortener
    ReasonCode.LINK_LOOKALIKE -> R.string.reason_link_lookalike
    ReasonCode.LINK_NOT_SECURE -> R.string.reason_link_not_secure
    ReasonCode.LINK_SUSPICIOUS_ENDING -> R.string.reason_link_ending
    ReasonCode.LINK_IP_ADDRESS -> R.string.reason_link_ip
    ReasonCode.LINK_SUSPICIOUS_WORDS -> R.string.reason_link_words
    ReasonCode.LINK_UNVERIFIED -> R.string.reason_link_unverified
    ReasonCode.LINK_OFFICIAL -> R.string.reason_link_official
    ReasonCode.KNOWN_SCAMMER -> R.string.reason_known_scammer
    ReasonCode.NUMBER_NOT_LISTED -> R.string.reason_number_not_listed
    ReasonCode.NUMBER_INVALID -> R.string.reason_number_invalid
    ReasonCode.NUMBER_FOREIGN -> R.string.reason_number_foreign
    ReasonCode.OVERLAY_ON_MOMO -> R.string.reason_overlay_on_momo
    ReasonCode.RECEIPT_VERIFIED -> R.string.reason_receipt_verified
    ReasonCode.NO_MATCHING_RECEIPT -> R.string.reason_no_matching_receipt
    ReasonCode.RECEIPT_MISMATCH -> R.string.reason_receipt_mismatch
    ReasonCode.NOTHING_FOUND -> R.string.reason_nothing_found
}
