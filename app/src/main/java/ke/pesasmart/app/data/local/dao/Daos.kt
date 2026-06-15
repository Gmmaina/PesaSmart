package ke.pesasmart.app.data.local.dao

import androidx.room.*
import ke.pesasmart.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow

// ─── Transaction DAO ──────────────────────────────────────────────────────────

@Dao
interface TransactionDao {

    @Query("""
        SELECT * FROM transactions
        WHERE timestamp BETWEEN :fromMs AND :toMs
        AND isFalsePositive = 0
        ORDER BY timestamp DESC
    """)
    fun getByRange(fromMs: Long, toMs: Long): Flow<List<TransactionEntity>>

    @Query("""
        SELECT * FROM transactions
        WHERE isFalsePositive = 0
        ORDER BY timestamp DESC
        LIMIT :limit
    """)
    fun getRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isFalsePositive = 0 ORDER BY timestamp DESC")
    fun getAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun getById(id: Long): Flow<TransactionEntity?>

    @Query("""
        SELECT * FROM transactions
        WHERE type = 'INCOMING' AND isFalsePositive = 0
        ORDER BY timestamp DESC
    """)
    fun getIncoming(): Flow<List<TransactionEntity>>

    // Aggregation query for category totals
    @Query("""
        SELECT category,
               SUM(amount)  AS totalAmount,
               COUNT(*)     AS txnCount
        FROM transactions
        WHERE timestamp BETWEEN :fromMs AND :toMs
        AND type = 'OUTGOING'
        AND isFalsePositive = 0
        GROUP BY category
        ORDER BY totalAmount DESC
    """)
    fun getCategoryTotals(fromMs: Long, toMs: Long): Flow<List<CategoryTotalRow>>

    // Merchant grouping
    @Query("""
        SELECT partyName,
               category,
               SUM(amount)  AS totalAmount,
               COUNT(*)     AS txnCount,
               MAX(timestamp) AS lastTs
        FROM transactions
        WHERE type = 'OUTGOING' AND isFalsePositive = 0
        GROUP BY partyName
        ORDER BY totalAmount DESC
    """)
    fun getMerchantSummaries(): Flow<List<MerchantSummaryRow>>

    // Full-text search
    @Query("""
        SELECT * FROM transactions
        WHERE isFalsePositive = 0
        AND (
            partyName LIKE '%' || :query || '%'
            OR partyRaw LIKE '%' || :query || '%'
            OR note LIKE '%' || :query || '%'
            OR reference LIKE '%' || :query || '%'
            OR (:amountQuery > 0 AND ABS(amount - :amountQuery) < 0.01)
        )
        AND (:type IS NULL OR type = :type)
        AND (:category IS NULL OR category = :category)
        ORDER BY timestamp DESC
    """)
    fun search(
        query: String,
        amountQuery: Double,
        type: String?,
        category: String?
    ): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE reference = :ref LIMIT 1")
    suspend fun getByReference(ref: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(transactions: List<TransactionEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("UPDATE transactions SET isFalsePositive = :flag WHERE id = :id")
    suspend fun setFalsePositive(id: Long, flag: Boolean)

    // Find potential duplicates (same amount + party within 10 minutes)
    @Query("""
        SELECT t1.* FROM transactions t1
        INNER JOIN transactions t2
            ON t1.id != t2.id
            AND t1.partyName = t2.partyName
            AND ABS(t1.amount - t2.amount) < 0.01
            AND ABS(t1.timestamp - t2.timestamp) < 600000
        WHERE t1.isFalsePositive = 0
        ORDER BY t1.timestamp DESC
    """)
    suspend fun getPotentialDuplicates(): List<TransactionEntity>
}

// ─── Intermediate result classes ──────────────────────────────────────────────

data class CategoryTotalRow(
    val category: String,
    val totalAmount: Double,
    val txnCount: Int
)

data class MerchantSummaryRow(
    val partyName: String,
    val category: String,
    val totalAmount: Double,
    val txnCount: Int,
    val lastTs: Long
)

// ─── Budget DAO ───────────────────────────────────────────────────────────────

@Dao
interface BudgetDao {

    @Query("SELECT * FROM budgets")
    fun getAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE category = :category")
    suspend fun getByCategory(category: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE category = :category")
    suspend fun deleteByCategory(category: String)
}

// ─── Allowed Sender DAO ───────────────────────────────────────────────────────

@Dao
interface AllowedSenderDao {

    @Query("SELECT * FROM allowed_senders ORDER BY displayName")
    fun getAll(): Flow<List<AllowedSenderEntity>>

    @Query("SELECT * FROM allowed_senders WHERE isEnabled = 1")
    suspend fun getEnabledSync(): List<AllowedSenderEntity>

    @Query("SELECT COUNT(*) FROM allowed_senders")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(senders: List<AllowedSenderEntity>)

    @Update
    suspend fun update(sender: AllowedSenderEntity)
}
