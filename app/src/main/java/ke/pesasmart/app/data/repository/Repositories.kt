package ke.pesasmart.app.data.repository

import ke.pesasmart.app.data.local.dao.*
import ke.pesasmart.app.data.local.entity.*
import ke.pesasmart.app.domain.model.*
import ke.pesasmart.app.domain.repository.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val dao: TransactionDao
) : TransactionRepository {

    override fun getTransactionsByMonth(month: YearMonth): Flow<List<Transaction>> {
        val zone = ZoneOffset.ofHours(3) // EAT
        val from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to   = month.atEndOfMonth().atTime(23, 59, 59).toInstant(zone).toEpochMilli()
        return dao.getByRange(from, to).map { it.map(TransactionEntity::toDomain) }
    }

    override fun getTransactionsByRange(from: LocalDateTime, to: LocalDateTime): Flow<List<Transaction>> {
        val zone = ZoneOffset.ofHours(3)
        return dao.getByRange(
            from.toInstant(zone).toEpochMilli(),
            to.toInstant(zone).toEpochMilli()
        ).map { it.map(TransactionEntity::toDomain) }
    }

    override fun getRecentTransactions(limit: Int): Flow<List<Transaction>> =
        dao.getRecent(limit).map { it.map(TransactionEntity::toDomain) }

    override fun getAllTransactions(): Flow<List<Transaction>> =
        dao.getAll().map { it.map(TransactionEntity::toDomain) }

    override fun getTransactionById(id: Long): Flow<Transaction?> =
        dao.getById(id).map { it?.toDomain() }

    override fun getIncomingTransactions(): Flow<List<Transaction>> =
        dao.getIncoming().map { it.map(TransactionEntity::toDomain) }

    override fun getCategoryTotals(month: YearMonth): Flow<List<CategoryTotal>> {
        val zone = ZoneOffset.ofHours(3)
        val from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to   = month.atEndOfMonth().atTime(23, 59, 59).toInstant(zone).toEpochMilli()
        return dao.getCategoryTotals(from, to).map { rows ->
            rows.map { row ->
                CategoryTotal(
                    category = Category.fromName(row.category),
                    total = row.totalAmount,
                    count = row.txnCount
                )
            }
        }
    }

    override fun getMerchantSummaries(): Flow<List<MerchantSummary>> =
        dao.getMerchantSummaries().map { rows ->
            rows.map { row ->
                MerchantSummary(
                    partyName = row.partyName,
                    total = row.totalAmount,
                    count = row.txnCount,
                    lastTransactionDate = LocalDateTime.ofEpochSecond(
                        row.lastTs / 1000, 0, ZoneOffset.ofHours(3)
                    ),
                    category = Category.fromName(row.category)
                )
            }
        }

    override fun search(query: String, type: TransactionType?, category: Category?): Flow<List<Transaction>> {
        val amountQuery = query.replace(",", "").toDoubleOrNull() ?: 0.0
        return dao.search(
            query = query,
            amountQuery = amountQuery,
            type = type?.name,
            category = category?.name
        ).map { it.map(TransactionEntity::toDomain) }
    }

    override suspend fun insert(transaction: Transaction): Long =
        dao.insert(transaction.toEntity())

    override suspend fun insertAll(transactions: List<Transaction>) {
        dao.insertAll(transactions.map { it.toEntity() })
    }

    override suspend fun update(transaction: Transaction) =
        dao.update(transaction.toEntity())

    override suspend fun delete(transaction: Transaction) =
        dao.delete(transaction.toEntity())

    override suspend fun markFalsePositive(id: Long, isFalsePositive: Boolean) =
        dao.setFalsePositive(id, isFalsePositive)

    override suspend fun existsByReference(reference: String): Boolean =
        dao.getByReference(reference) != null

    override suspend fun findDuplicates(): List<List<Transaction>> {
        val dups = dao.getPotentialDuplicates().map { it.toDomain() }
        return dups.groupBy { "${it.partyName}-${it.amount}" }.values
            .filter { it.size > 1 }.toList()
    }
}

@Singleton
class BudgetRepositoryImpl @Inject constructor(
    private val dao: BudgetDao,
    private val txnDao: TransactionDao
) : BudgetRepository {

    override fun getAllBudgets(): Flow<List<Budget>> =
        dao.getAll().map { it.map(BudgetEntity::toDomain) }

    override fun getBudgetStatuses(month: YearMonth): Flow<List<BudgetStatus>> {
        val zone = ZoneOffset.ofHours(3)
        val from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to   = month.atEndOfMonth().atTime(23, 59, 59).toInstant(zone).toEpochMilli()

        return kotlinx.coroutines.flow.combine(
            dao.getAll(),
            txnDao.getCategoryTotals(from, to)
        ) { budgets, totals ->
            budgets.map { budgetEntity ->
                val budget = budgetEntity.toDomain()
                val spent = totals.firstOrNull {
                    it.category == budget.category.name
                }?.totalAmount ?: 0.0
                BudgetStatus(budget = budget, spent = spent)
            }
        }
    }

    override suspend fun setBudget(budget: Budget) =
        dao.upsert(budget.toEntity())

    override suspend fun deleteBudget(category: Category) =
        dao.deleteByCategory(category.name)
}

@Singleton
class SenderRepositoryImpl @Inject constructor(
    private val dao: AllowedSenderDao
) : SenderRepository {

    override fun getAllSenders(): Flow<List<AllowedSender>> =
        dao.getAll().map { it.map(AllowedSenderEntity::toDomain) }

    override suspend fun getSendersSync(): List<AllowedSender> =
        dao.getEnabledSync().map { it.toDomain() }

    override suspend fun updateSender(sender: AllowedSender) =
        dao.update(sender.toEntity())

    override suspend fun seedDefaultSenders() {
        if (dao.count() == 0) {
            dao.insertAll(DEFAULT_SENDERS)
        }
    }
}
