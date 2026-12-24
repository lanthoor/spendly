package dev.lanthoor.spendly.data.repository

import android.util.Log
import dev.lanthoor.spendly.data.local.dao.IncomeDao
import dev.lanthoor.spendly.data.local.entities.IncomeEntity
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.core.model.finance.IncomeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IncomeRepositoryImpl @Inject constructor(
    private val incomeDao: IncomeDao
) : IncomeRepository {

    override suspend fun insertIncome(income: Income): Long {
        return incomeDao.insert(incomeEntityFrom(income))
    }

    override suspend fun updateIncome(income: Income) {
        incomeDao.update(incomeEntityFrom(income))
    }

    override suspend fun setSmsReviewed(id: Long, reviewed: Boolean) {
        incomeDao.setSmsReviewed(id, reviewed)
    }

    override suspend fun deleteIncome(income: Income) = withContext(Dispatchers.IO) {
        try {
            incomeDao.delete(incomeEntityFrom(income))
        } catch (e: Exception) {
            Log.e("IncomeRepository", "Failed to delete income: ${income.id}", e)
            throw e
        }
    }

    override fun getIncomeById(id: Long): Flow<Income?> {
        return incomeDao.getIncomeById(id).map { it?.let { entity -> incomeFrom(entity) } }
    }

    override fun getAllIncome(): Flow<List<Income>> {
        return incomeDao.getAllIncome().map { entities ->
            entities.map { incomeFrom(it) }
        }
    }

    override fun getIncomeByDateRange(startDate: Long, endDate: Long): Flow<List<Income>> {
        return incomeDao.getIncomeByDateRange(startDate, endDate).map { entities ->
            entities.map { incomeFrom(it) }
        }
    }

    override fun getIncomeBySource(source: IncomeSource): Flow<List<Income>> {
        return incomeDao.getIncomeBySource(source.name).map { entities ->
            entities.map { incomeFrom(it) }
        }
    }

    override fun getIncomeByAccount(accountId: Long): Flow<List<Income>> {
        return incomeDao.getIncomeByAccount(accountId).map { entities ->
            entities.map { incomeFrom(it) }
        }
    }

    override fun getRefunds(): Flow<List<Income>> {
        return incomeDao.getAllIncome().map { entities ->
            entities.filter { it.linkedExpenseId != null }.map { incomeFrom(it) }
        }
    }

    override fun getRecurringIncome(): Flow<List<Income>> {
        return incomeDao.getAllIncome().map { entities ->
            entities.filter { it.isRecurring }.map { incomeFrom(it) }
        }
    }

    override fun getTotalIncomeInRange(startDate: Long, endDate: Long): Flow<Long> {
        return incomeDao.getTotalIncomeByDateRange(startDate, endDate).map { it ?: 0L }
    }

    override fun getTotalIncomeBySource(
        source: IncomeSource,
        startDate: Long,
        endDate: Long
    ): Flow<Long> {
        return incomeDao.getTotalIncomeBySource(source.name, startDate, endDate).map { it ?: 0L }
    }

    override fun getRecentIncome(limit: Int): Flow<List<Income>> {
        return incomeDao.getRecentIncome(limit).map { entities ->
            entities.map { incomeFrom(it) }
        }
    }

    override suspend fun getSmsLinkedIncomeSince(minSmsTimestamp: Long): List<Income> {
        return incomeDao.getSmsLinkedSnapshotSince(minSmsTimestamp)
            .map { incomeFrom(it) }
    }

    override suspend fun getIncomeByIds(ids: List<Long>): List<Income> {
        if (ids.isEmpty()) return emptyList()
        return incomeDao.getIncomeByIds(ids).map { incomeFrom(it) }
    }

    private fun incomeFrom(entity: IncomeEntity): Income {
        return Income(
            id = entity.id,
            amount = entity.amount,
            categoryId = entity.categoryId,
            source = IncomeSource.fromStringOrDefault(entity.source, IncomeSource.OTHER),
            date = entity.date,
            description = entity.description,
            accountId = entity.accountId,
            isRecurring = entity.isRecurring,
            linkedExpenseId = entity.linkedExpenseId,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
            smsSourceId = entity.smsSourceId,
            smsBody = entity.smsBody,
            smsConfidence = entity.smsConfidence,
            smsTimestamp = entity.smsTimestamp,
            smsReviewed = entity.smsReviewed
        )
    }

    private fun incomeEntityFrom(income: Income): IncomeEntity {
        return IncomeEntity(
            id = income.id,
            amount = income.amount,
            categoryId = income.categoryId,
            source = income.source.name,
            date = income.date,
            description = income.description,
            accountId = income.accountId,
            isRecurring = income.isRecurring,
            linkedExpenseId = income.linkedExpenseId,
            createdAt = income.createdAt,
            modifiedAt = income.modifiedAt,
            smsSourceId = income.smsSourceId,
            smsBody = income.smsBody,
            smsConfidence = income.smsConfidence,
            smsTimestamp = income.smsTimestamp,
            smsReviewed = income.smsReviewed
        )
    }
}
