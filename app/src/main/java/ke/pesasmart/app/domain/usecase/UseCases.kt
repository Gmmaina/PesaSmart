package ke.pesasmart.app.domain.usecase

import ke.pesasmart.app.domain.model.*
import ke.pesasmart.app.domain.repository.TransactionRepository
import ke.pesasmart.app.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.YearMonth
import javax.inject.Inject

// ─── Get Dashboard Summary ────────────────────────────────────────────────────

class GetDashboardUseCase @Inject constructor(
    private val txnRepo: TransactionRepository
) {
    operator fun invoke(month: YearMonth = YearMonth.now()): Flow<MonthSummary> =
        txnRepo.getTransactionsByMonth(month).map { transactions ->
            val active = transactions.filter { !it.isFalsePositive }
            val spent = active.filter { it.isOutgoing }.sumOf { it.amount }
            val received = active.filter { it.isIncoming }.sumOf { it.amount }
            val topCat = active.filter { it.isOutgoing }
                .groupBy { it.category }
                .maxByOrNull { it.value.sumOf { t -> t.amount } }?.key
            val largest = active.maxByOrNull { it.amount }

            MonthSummary(
                totalSpent = spent,
                totalReceived = received,
                transactionCount = active.size,
                topCategory = topCat,
                largestTransaction = largest
            )
        }
}

// ─── Get Transactions ─────────────────────────────────────────────────────────

class GetTransactionsUseCase @Inject constructor(
    private val repo: TransactionRepository
) {
    fun forMonth(month: YearMonth): Flow<List<Transaction>> =
        repo.getTransactionsByMonth(month)

    fun recent(limit: Int = 10): Flow<List<Transaction>> =
        repo.getRecentTransactions(limit)

    fun search(query: String, type: TransactionType? = null,
               category: Category? = null): Flow<List<Transaction>> =
        repo.search(query, type, category)
}

// ─── Add / Edit Transaction ───────────────────────────────────────────────────

class SaveTransactionUseCase @Inject constructor(
    private val repo: TransactionRepository
) {
    suspend fun insert(transaction: Transaction): Long =
        repo.insert(transaction)

    suspend fun update(transaction: Transaction) =
        repo.update(transaction)

    suspend fun delete(transaction: Transaction) =
        repo.delete(transaction)

    suspend fun markFalsePositive(id: Long) =
        repo.markFalsePositive(id, true)
}

// ─── Category Analytics ───────────────────────────────────────────────────────

class GetCategoryTotalsUseCase @Inject constructor(
    private val repo: TransactionRepository
) {
    operator fun invoke(month: YearMonth = YearMonth.now()): Flow<List<CategoryTotal>> =
        repo.getCategoryTotals(month).map { totals ->
            val grandTotal = totals.sumOf { it.total }
            totals.map { ct ->
                ct.copy(
                    percentOfTotal = if (grandTotal > 0)
                        (ct.total / grandTotal) * 100 else 0.0
                )
            }.sortedByDescending { it.total }
        }
}

// ─── Merchant Grouping ────────────────────────────────────────────────────────

class GetMerchantSummariesUseCase @Inject constructor(
    private val repo: TransactionRepository
) {
    operator fun invoke(): Flow<List<MerchantSummary>> =
        repo.getMerchantSummaries()
}

// ─── Budget Status ────────────────────────────────────────────────────────────

class GetBudgetStatusesUseCase @Inject constructor(
    private val budgetRepo: BudgetRepository
) {
    operator fun invoke(month: YearMonth = YearMonth.now()): Flow<List<BudgetStatus>> =
        budgetRepo.getBudgetStatuses(month)
}

class SetBudgetUseCase @Inject constructor(
    private val budgetRepo: BudgetRepository
) {
    suspend operator fun invoke(budget: Budget) = budgetRepo.setBudget(budget)
}

// ─── Insights ─────────────────────────────────────────────────────────────────

class ComputeInsightsUseCase @Inject constructor(
    private val txnRepo: TransactionRepository
) {
    operator fun invoke(): Flow<List<Insight>> {
        val thisMonth = YearMonth.now()
        val lastMonth = thisMonth.minusMonths(1)

        return combine(
            txnRepo.getTransactionsByMonth(thisMonth),
            txnRepo.getTransactionsByMonth(lastMonth),
            txnRepo.getMerchantSummaries()
        ) { thisTxns, lastTxns, merchants ->
            val insights = mutableListOf<Insight>()

            val thisSpent = thisTxns.filter { it.isOutgoing && !it.isFalsePositive }
                .sumOf { it.amount }
            val lastSpent = lastTxns.filter { it.isOutgoing && !it.isFalsePositive }
                .sumOf { it.amount }

            // Spending comparison
            if (lastSpent > 0 && thisSpent > 0) {
                val pct = ((thisSpent - lastSpent) / lastSpent) * 100
                val absPct = Math.abs(pct).toInt()
                if (pct > 10) {
                    insights.add(Insight(
                        "Your spending is up $absPct% compared to last month.",
                        InsightType.WARNING
                    ))
                } else if (pct < -10) {
                    insights.add(Insight(
                        "Great job! You've spent $absPct% less than last month.",
                        InsightType.POSITIVE
                    ))
                }
            }

            // Top category
            val topCategory = thisTxns
                .filter { it.isOutgoing && !it.isFalsePositive }
                .groupBy { it.category }
                .maxByOrNull { it.value.sumOf { t -> t.amount } }
            topCategory?.let { (cat, txns) ->
                val total = txns.sumOf { it.amount }
                insights.add(Insight(
                    "Your top spending category is ${cat.label} — KSh ${"%.0f".format(total)} this month.",
                    InsightType.INFO
                ))
            }

            // Most frequent merchant
            merchants.maxByOrNull { it.count }?.let { top ->
                if (top.count >= 3) {
                    insights.add(Insight(
                        "You've transacted with ${top.partyName} ${top.count} times this month.",
                        InsightType.INFO
                    ))
                }
            }

            insights
        }
    }
}
