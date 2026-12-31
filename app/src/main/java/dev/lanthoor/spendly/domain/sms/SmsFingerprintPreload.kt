package dev.lanthoor.spendly.domain.sms

import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income

object SmsFingerprintPreload {
    fun fromExpenses(expenses: List<Expense>): List<SmsFingerprint> {
        return expenses.flatMap { expense ->
            val smsBody = expense.smsBody ?: return@flatMap emptyList()
            val smsTimestamp = expense.smsTimestamp ?: return@flatMap emptyList()
            fingerprints(smsBody, smsTimestamp)
        }
    }

    fun fromIncome(incomeList: List<Income>): List<SmsFingerprint> {
        return incomeList.flatMap { income ->
            val smsBody = income.smsBody ?: return@flatMap emptyList()
            val smsTimestamp = income.smsTimestamp ?: return@flatMap emptyList()
            fingerprints(smsBody, smsTimestamp)
        }
    }

    private fun fingerprints(smsBody: String, smsTimestamp: Long): List<SmsFingerprint> {
        // One without a reading still stands for the message itself
        return SmsParser.readings(smsBody, smsTimestamp).ifEmpty { listOf(null) }.map { parsed ->
            SmsFingerprintFactory.create(sender = null, body = smsBody, timestamp = smsTimestamp, parsed = parsed)
        }
    }
}
