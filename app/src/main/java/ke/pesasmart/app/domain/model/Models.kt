package ke.pesasmart.app.domain.model

import java.time.LocalDateTime

// ─── Transaction ─────────────────────────────────────────────────────────────

data class Transaction(
    val id: Long = 0,
    val amount: Double,
    val type: TransactionType,
    val timestamp: LocalDateTime,
    val category: Category,
    val partyName: String,
    val partyRaw: String,
    val service: String,          // "M-Pesa", "Equity Bank", "KCB"…
    val reference: String? = null,
    val balance: Double? = null,  // account balance after transaction
    val note: String? = null,
    val isFalsePositive: Boolean = false,
    val isManual: Boolean = false,
    val smsSender: String? = null,
    val smsBody: String? = null,
    val createdAt: LocalDateTime = LocalDateTime.now()
) {
    val isIncoming get() = type == TransactionType.INCOMING
    val isOutgoing get() = type == TransactionType.OUTGOING

    fun formattedAmount(): String {
        val prefix = if (isIncoming) "+" else "-"
        return "$prefix KSh ${"%,.2f".format(amount)}"
    }
}

enum class TransactionType(val label: String) {
    INCOMING("Received"),
    OUTGOING("Sent")
}

// ─── Category ─────────────────────────────────────────────────────────────────

enum class Category(
    val label: String,
    val emoji: String,
    val colorHex: String
) {
    FOOD("Food", "🍎", "#22c55e"),
    TRANSPORT("Transport", "🚗", "#3b82f6"),
    RENT("Rent", "🏠", "#f59e0b"),
    BILLS("Bills", "💡", "#8b5cf6"),
    SHOPPING("Shopping", "🛍️", "#ec4899"),
    AIRTIME_DATA("Airtime & Data", "📱", "#06b6d4"),
    TRANSFERS("Transfers", "💸", "#14b8a6"),
    RECEIVED("Received", "↓", "#16a34a"),
    OTHER("Other", "📦", "#6b7280");

    companion object {
        fun fromName(name: String): Category =
            entries.firstOrNull {
                it.name.equals(name, ignoreCase = true)
            } ?: OTHER
    }
}

// ─── Budget ───────────────────────────────────────────────────────────────────

data class Budget(
    val category: Category,
    val monthlyLimit: Double,
    val alertAt80Percent: Boolean = true,
    val updatedAt: LocalDateTime = LocalDateTime.now()
)

data class BudgetStatus(
    val budget: Budget,
    val spent: Double,
    val percentUsed: Double = if (budget.monthlyLimit > 0)
        (spent / budget.monthlyLimit) * 100 else 0.0,
    val remaining: Double = budget.monthlyLimit - spent,
    val isExceeded: Boolean = spent > budget.monthlyLimit,
    val isNearing: Boolean = percentUsed >= 80 && !isExceeded
)

// ─── Summary models ───────────────────────────────────────────────────────────

data class CategoryTotal(
    val category: Category,
    val total: Double,
    val count: Int,
    val percentOfTotal: Double = 0.0
)

data class MerchantSummary(
    val partyName: String,
    val total: Double,
    val count: Int,
    val lastTransactionDate: LocalDateTime,
    val category: Category
)

data class MonthSummary(
    val totalSpent: Double,
    val totalReceived: Double,
    val netBalance: Double = totalReceived - totalSpent,
    val transactionCount: Int,
    val topCategory: Category?,
    val largestTransaction: Transaction?
)

data class Insight(
    val message: String,
    val type: InsightType
)

enum class InsightType { INFO, WARNING, POSITIVE }

// ─── Allowed Sender ───────────────────────────────────────────────────────────

data class AllowedSender(
    val sender: String,       // SMS originator address e.g. "MPESA"
    val displayName: String,
    val isEnabled: Boolean,
    val parserType: String    // "mpesa" | "equity" | "kcb" | "ncba" | "generic"
)
