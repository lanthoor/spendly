package dev.lanthoor.spendly.domain.sms

import kotlin.math.abs

class SmsDuplicateDetector {
    enum class DuplicateReason {
        STRICT,
        SEMANTIC
    }

    companion object {
        /** How far apart two times of one message can be. */
        const val SAME_MESSAGE_MS = 5 * 1000L
        const val SEMANTIC_WINDOW_MS = 10 * 60 * 1000L
        const val REFERENCE_WINDOW_MS = 24 * 60 * 60 * 1000L
    }

    private val byBody = mutableMapOf<String, MutableList<SmsFingerprint>>()
    private val byPayment = mutableMapOf<String, MutableList<SmsFingerprint>>()
    private val byReference = mutableMapOf<String, MutableList<SmsFingerprint>>()

    fun preload(fingerprints: Iterable<SmsFingerprint>) {
        fingerprints.forEach { markSeen(it) }
    }

    /**
     * Why the message reports a payment already seen, or null when it doesn't.
     *
     * Two payments can look alike, such as the same amount to the same place a few minutes apart,
     * so only a repeat of one message, a shared reference number or a differently worded second
     * report count as duplicates.
     */
    fun findDuplicateReason(fingerprint: SmsFingerprint): DuplicateReason? = when {
        isSameMessage(fingerprint) -> DuplicateReason.STRICT
        hasSameReference(fingerprint) || isSecondReport(fingerprint) -> DuplicateReason.SEMANTIC
        else -> null
    }

    fun markSeen(fingerprint: SmsFingerprint) {
        byBody.getOrPut(fingerprint.body) { mutableListOf() }.add(fingerprint)
        fingerprint.paymentKey?.let { byPayment.getOrPut(it) { mutableListOf() }.add(fingerprint) }
        fingerprint.referenceKey?.let { byReference.getOrPut(it) { mutableListOf() }.add(fingerprint) }
    }

    private fun isSameMessage(fingerprint: SmsFingerprint): Boolean =
        byBody[fingerprint.body].orEmpty().any {
            it.isFromSameSenderAs(fingerprint) && it.isWithin(SAME_MESSAGE_MS, fingerprint)
        }

    /** One payment reported twice, such as by the bank and by the payment app. */
    private fun hasSameReference(fingerprint: SmsFingerprint): Boolean =
        byReference[fingerprint.referenceKey].orEmpty().any { it.isWithin(REFERENCE_WINDOW_MS, fingerprint) }

    /**
     * The same amount, account and place soon after. A bank words each message about a payment the
     * same way, so two alike from it are two payments, not one reported twice.
     */
    private fun isSecondReport(fingerprint: SmsFingerprint): Boolean =
        byPayment[fingerprint.paymentKey].orEmpty().any {
            it.isFromSameSenderAs(fingerprint) &&
                it.wording != fingerprint.wording &&
                it.isWithin(SEMANTIC_WINDOW_MS, fingerprint)
        }

    // A saved transaction doesn't say who sent its message
    private fun SmsFingerprint.isFromSameSenderAs(other: SmsFingerprint) =
        sender.isEmpty() || other.sender.isEmpty() || sender == other.sender

    private fun SmsFingerprint.isWithin(window: Long, other: SmsFingerprint) =
        abs(timestamp - other.timestamp) <= window
}
