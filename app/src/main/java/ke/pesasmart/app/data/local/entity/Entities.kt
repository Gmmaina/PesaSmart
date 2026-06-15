package ke.pesasmart.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ke.pesasmart.app.domain.model.*
import java.time.LocalDateTime

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["reference"], unique = false),
        Index(value = ["partyName"]),
        Index(value = ["category"]),
        Index(value = ["type"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val amount: Double,
    val type: String,              // TransactionType.name
    val timestamp: Long,           // epoch millis
    val category: String,          // Category.name
    val partyName: String,         // normalized
    val partyRaw: String,          // original from SMS
    val service: String,           // "M-Pesa", "Equity Bank"…
    val reference: String? = null, // transaction code e.g. QK42XJ1Y
    val balance: Double? = null,   // account balance after txn
    val note: String? = null,
    val isFalsePositive: Boolean = false,
    val isManual: Boolean = false,
    val smsSender: String? = null, // original SMS sender address
    val smsBody: String? = null,   // raw SMS body (stored encrypted via DB)
    val createdAt: Long = System.currentTimeMillis()
)

fun TransactionEntity.toDomain() = Transaction(
    id = id,
    amount = amount,
    type = TransactionType.valueOf(type),
    timestamp = LocalDateTime.ofEpochSecond(timestamp / 1000, 0,
        java.time.ZoneOffset.ofHours(3)), // EAT
    category = Category.fromName(category),
    partyName = partyName,
    partyRaw = partyRaw,
    service = service,
    reference = reference,
    balance = balance,
    note = note,
    isFalsePositive = isFalsePositive,
    isManual = isManual,
    smsSender = smsSender,
    smsBody = smsBody,
    createdAt = LocalDateTime.ofEpochSecond(createdAt / 1000, 0,
        java.time.ZoneOffset.ofHours(3))
)

fun Transaction.toEntity() = TransactionEntity(
    id = id,
    amount = amount,
    type = type.name,
    timestamp = timestamp.toEpochSecond(java.time.ZoneOffset.ofHours(3)) * 1000,
    category = category.name,
    partyName = partyName,
    partyRaw = partyRaw,
    service = service,
    reference = reference,
    balance = balance,
    note = note,
    isFalsePositive = isFalsePositive,
    isManual = isManual,
    smsSender = smsSender,
    smsBody = smsBody,
    createdAt = createdAt.toEpochSecond(java.time.ZoneOffset.ofHours(3)) * 1000
)

// ─── Budget entity ────────────────────────────────────────────────────────────

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey
    val category: String,          // Category.name
    val monthlyLimit: Double,
    val alertAt80Percent: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

fun BudgetEntity.toDomain() = Budget(
    category = Category.fromName(category),
    monthlyLimit = monthlyLimit,
    alertAt80Percent = alertAt80Percent
)

fun Budget.toEntity() = BudgetEntity(
    category = category.name,
    monthlyLimit = monthlyLimit,
    alertAt80Percent = alertAt80Percent
)

// ─── Allowed sender entity ────────────────────────────────────────────────────

@Entity(tableName = "allowed_senders")
data class AllowedSenderEntity(
    @PrimaryKey
    val sender: String,
    val displayName: String,
    val isEnabled: Boolean = true,
    val parserType: String         // "mpesa" | "equity" | "kcb" | "ncba" | "generic"
)

fun AllowedSenderEntity.toDomain() = AllowedSender(
    sender = sender,
    displayName = displayName,
    isEnabled = isEnabled,
    parserType = parserType
)

fun AllowedSender.toEntity() = AllowedSenderEntity(
    sender = sender,
    displayName = displayName,
    isEnabled = isEnabled,
    parserType = parserType
)

// ─── Pre-seeded senders ───────────────────────────────────────────────────────

val DEFAULT_SENDERS = listOf(
    AllowedSenderEntity("MPESA",    "M-Pesa",       true,  "mpesa"),
    AllowedSenderEntity("Equity",   "Equity Bank",  true,  "equity"),
    AllowedSenderEntity("KCBBANK",  "KCB Bank",     true,  "kcb"),
    AllowedSenderEntity("NCBABANK", "NCBA Bank",    false, "ncba"),
    AllowedSenderEntity("COOPBANK", "Co-op Bank",   false, "generic"),
    AllowedSenderEntity("ABSA",     "Absa Bank",    false, "generic"),
    AllowedSenderEntity("STANCHART","Standard Chartered", false, "generic"),
    AllowedSenderEntity("FAMILYBK", "Family Bank",  false, "generic"),
    AllowedSenderEntity("STANBIC", "Stanbic Bank",  false, "generic"),
    AllowedSenderEntity("IANDMBANK", "I&M Bank",  false, "generic"),
)
