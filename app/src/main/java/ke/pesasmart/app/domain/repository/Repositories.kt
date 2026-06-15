package ke.pesasmart.app.domain.repository

import ke.pesasmart.app.domain.model.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime
import java.time.YearMonth

interface TransactionRepository {

    // ── Read ──────────────────────────────────────────────────────────────────

    fun getTransactionsByMonth(month: YearMonth): Flow<List<Transaction>>

    fun getTransactionsByRange(from: LocalDateTime, to: LocalDateTime): Flow<List<Transaction>>

    fun getRecentTransactions(limit: Int): Flow<List<Transaction>>

    fun getAllTransactions(): Flow<List<Transaction>>

    fun getTransactionById(id: Long): Flow<Transaction?>

    fun getIncomingTransactions(): Flow<List<Transaction>>

    fun getCategoryTotals(month: YearMonth): Flow<List<CategoryTotal>>

    fun getMerchantSummaries(): Flow<List<MerchantSummary>>

    fun search(query: String, type: TransactionType? = null,
               category: Category? = null): Flow<List<Transaction>>

    // ── Write ─────────────────────────────────────────────────────────────────

    suspend fun insert(transaction: Transaction): Long

    suspend fun insertAll(transactions: List<Transaction>)

    suspend fun update(transaction: Transaction)

    suspend fun delete(transaction: Transaction)

    suspend fun markFalsePositive(id: Long, isFalsePositive: Boolean)

    // ── Duplicate detection ───────────────────────────────────────────────────

    suspend fun existsByReference(reference: String): Boolean

    suspend fun findDuplicates(): List<List<Transaction>>
}

interface BudgetRepository {
    fun getAllBudgets(): Flow<List<Budget>>

    fun getBudgetStatuses(month: YearMonth): Flow<List<BudgetStatus>>

    suspend fun setBudget(budget: Budget)

    suspend fun deleteBudget(category: Category)
}

interface SenderRepository {
    fun getAllSenders(): Flow<List<AllowedSender>>

    suspend fun getSendersSync(): List<AllowedSender>

    suspend fun updateSender(sender: AllowedSender)

    suspend fun seedDefaultSenders()
}

interface PreferencesRepository {
    val isOnboardingComplete: Flow<Boolean>
    val isLockEnabled: Flow<Boolean>
    val pinHash: Flow<String?>
    val lastSyncTimestamp: Flow<Long>

    suspend fun setOnboardingComplete(complete: Boolean)
    suspend fun setLockEnabled(enabled: Boolean)
    suspend fun setPinHash(hash: String?)
    suspend fun setLastSyncTimestamp(ts: Long)
}
