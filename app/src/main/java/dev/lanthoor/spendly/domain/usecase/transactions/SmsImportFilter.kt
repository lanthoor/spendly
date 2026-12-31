package dev.lanthoor.spendly.domain.usecase.transactions

import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.repository.ImportedSmsRepository
import dev.lanthoor.spendly.domain.sms.ParsedTransaction
import dev.lanthoor.spendly.domain.sms.SmsDuplicateDetector
import dev.lanthoor.spendly.domain.sms.SmsFingerprintFactory
import dev.lanthoor.spendly.domain.sms.SmsFingerprintPreload
import javax.inject.Inject

/**
 * Decides whether an SMS becomes a transaction, for both the live message and the inbox scan.
 *
 * A new one is made for each run, as it remembers what that run has seen.
 */
class SmsImportFilter @Inject constructor(private val imported: ImportedSmsRepository) {

    private val detector = SmsDuplicateDetector()

    fun preload(expenses: List<Expense>, income: List<Income>) {
        detector.preload(
            SmsFingerprintPreload.fromExpenses(expenses) + SmsFingerprintPreload.fromIncome(income)
        )
    }

    /**
     * Calls [save] unless the message has been read before or reports a payment that already has a
     * transaction. Either way it is remembered. Returns whether [save] was called.
     *
     * [sentAt] and [receivedAt] are as in [ImportedSmsRepository.isImported].
     */
    suspend fun import(
        sender: String,
        body: String,
        sentAt: Long?,
        receivedAt: Long?,
        parsed: ParsedTransaction,
        save: suspend () -> Unit
    ): Boolean {
        val time = requireNotNull(sentAt ?: receivedAt) { "A message has a time" }
        val fingerprint = SmsFingerprintFactory.create(sender, body, time, parsed)
        if (imported.isImported(sender, body, sentAt, receivedAt)) {
            detector.markSeen(fingerprint)
            return false
        }
        val isNew = detector.findDuplicateReason(fingerprint) == null
        if (isNew) save()
        imported.remember(sender, body, time)
        detector.markSeen(fingerprint)
        return isNew
    }
}
