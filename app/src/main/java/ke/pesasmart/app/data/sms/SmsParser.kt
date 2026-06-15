package ke.pesasmart.app.data.sms

import ke.pesasmart.app.domain.model.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// ─── Parsed result ────────────────────────────────────────────────────────────

data class ParsedSms(
    val amount: Double,
    val type: TransactionType,
    val partyRaw: String,
    val partyName: String,
    val service: String,
    val reference: String?,
    val balance: Double?,
    val timestamp: LocalDateTime,
    val rawBody: String
)

// ─── Parser interface ─────────────────────────────────────────────────────────

interface SmsParser {
    fun canParse(sender: String, body: String): Boolean
    fun parse(sender: String, body: String): ParsedSms?
}

// ─── Factory ──────────────────────────────────────────────────────────────────

object SmsParserFactory {
    private val parsers: List<SmsParser> = listOf(
        MpesaParser(),
        EquityBankParser(),
        KcbParser(),
        NcbaParser(),
        GenericBankParser()
    )

    fun parse(sender: String, body: String): ParsedSms? =
        parsers.firstOrNull { it.canParse(sender, body) }?.parse(sender, body)
}

// ─── M-Pesa Parser ────────────────────────────────────────────────────────────

class MpesaParser : SmsParser {

    companion object {
        // Transaction reference code
        private val REF = Regex("""^([A-Z0-9]{8,12})\s+Confirmed""")

        // Outgoing: sent money to person/paybill/till
        private val SENT_PERSON = Regex(
            """Ksh\s*([\d,]+(?:\.\d{2})?)\s+sent to\s+([A-Z][A-Z\s\d]+?)(?:\s+\d{9,12})?\s+on""",
            RegexOption.IGNORE_CASE
        )
        private val PAID_PAYBILL = Regex(
            """Ksh\s*([\d,]+(?:\.\d{2})?)\s+paid to\s+(.+?)(?:\s+on|\.)""",
            RegexOption.IGNORE_CASE
        )
        private val AIRTIME = Regex(
            """You bought Ksh\s*([\d,]+(?:\.\d{2})?)\s+of airtime""",
            RegexOption.IGNORE_CASE
        )
        private val WITHDRAW = Regex(
            """Ksh\s*([\d,]+(?:\.\d{2})?)\s+withdrawn from\s+(.+?)\s+on""",
            RegexOption.IGNORE_CASE
        )

        // Incoming: received money
        private val RECEIVED = Regex(
            """received Ksh\s*([\d,]+(?:\.\d{2})?)\s+from\s+([A-Z][A-Z\s\d]+?)(?:\s+\d{9,12})?\s+on""",
            RegexOption.IGNORE_CASE
        )

        // Balance
        private val BALANCE = Regex(
            """(?:M-PESA balance|balance is)\s+Ksh\s*([\d,]+(?:\.\d{2})?)""",
            RegexOption.IGNORE_CASE
        )

        // Date/time
        private val DATE_TIME = Regex(
            """(\d{1,2}/\d{1,2}/\d{2,4})\s+at\s+(\d{1,2}:\d{2}\s*[AP]M)""",
            RegexOption.IGNORE_CASE
        )
        private val DATE_FMT = DateTimeFormatter.ofPattern("d/M/yy h:mm a", Locale.ENGLISH)
    }

    override fun canParse(sender: String, body: String): Boolean =
        sender.equals("MPESA", ignoreCase = true) ||
                (body.contains("M-PESA", ignoreCase = true) && body.contains("Ksh"))

    override fun parse(sender: String, body: String): ParsedSms? {
        val ref = REF.find(body)?.groupValues?.get(1)
        val balance = BALANCE.find(body)?.groupValues?.get(1)?.toAmount()
        val ts = parseDatetime(body)

        // --- RECEIVED ---
        RECEIVED.find(body)?.let { m ->
            return ParsedSms(
                amount = m.groupValues[1].toAmount(),
                type = TransactionType.INCOMING,
                partyRaw = m.groupValues[2].trim(),
                partyName = normalizeName(m.groupValues[2]),
                service = "M-Pesa",
                reference = ref,
                balance = balance,
                timestamp = ts,
                rawBody = body
            )
        }

        // --- AIRTIME ---
        AIRTIME.find(body)?.let { m ->
            return ParsedSms(
                amount = m.groupValues[1].toAmount(),
                type = TransactionType.OUTGOING,
                partyRaw = "Safaricom Airtime",
                partyName = "Safaricom Airtime",
                service = "M-Pesa",
                reference = ref,
                balance = balance,
                timestamp = ts,
                rawBody = body
            )
        }

        // --- PAYBILL ---
        PAID_PAYBILL.find(body)?.let { m ->
            return ParsedSms(
                amount = m.groupValues[1].toAmount(),
                type = TransactionType.OUTGOING,
                partyRaw = m.groupValues[2].trim(),
                partyName = normalizeName(m.groupValues[2]),
                service = "M-Pesa",
                reference = ref,
                balance = balance,
                timestamp = ts,
                rawBody = body
            )
        }

        // --- SEND PERSON ---
        SENT_PERSON.find(body)?.let { m ->
            return ParsedSms(
                amount = m.groupValues[1].toAmount(),
                type = TransactionType.OUTGOING,
                partyRaw = m.groupValues[2].trim(),
                partyName = normalizeName(m.groupValues[2]),
                service = "M-Pesa",
                reference = ref,
                balance = balance,
                timestamp = ts,
                rawBody = body
            )
        }

        // --- WITHDRAW ---
        WITHDRAW.find(body)?.let { m ->
            return ParsedSms(
                amount = m.groupValues[1].toAmount(),
                type = TransactionType.OUTGOING,
                partyRaw = "Agent Withdrawal",
                partyName = "Agent Withdrawal",
                service = "M-Pesa",
                reference = ref,
                balance = balance,
                timestamp = ts,
                rawBody = body
            )
        }

        return null
    }

    private fun parseDatetime(body: String): LocalDateTime {
        return try {
            val m = DATE_TIME.find(body)
            if (m != null) {
                val dateStr = "${m.groupValues[1]} ${m.groupValues[2].trim()}"
                LocalDateTime.parse(dateStr, DATE_FMT)
            } else LocalDateTime.now()
        } catch (_: Exception) {
            LocalDateTime.now()
        }
    }
}

// ─── Equity Bank Parser ───────────────────────────────────────────────────────

class EquityBankParser : SmsParser {

    companion object {
        private val DEBIT = Regex(
            """Acc\s+\*+(\d+)\s+debited\s+KES\s+([\d,]+(?:\.\d{2})?)""",
            RegexOption.IGNORE_CASE
        )
        private val CREDIT = Regex(
            """Acc\s+\*+(\d+)\s+credited\s+KES\s+([\d,]+(?:\.\d{2})?)""",
            RegexOption.IGNORE_CASE
        )
        private val PAYEE = Regex("""to\s+(.+?)\s+on""", RegexOption.IGNORE_CASE)
        private val PAYER = Regex("""from\s+(.+?)\s+on""", RegexOption.IGNORE_CASE)
        private val BAL = Regex("""Bal\s+KES\s+([\d,]+(?:\.\d{2})?)""", RegexOption.IGNORE_CASE)
    }

    override fun canParse(sender: String, body: String): Boolean =
        sender.equals("Equity", ignoreCase = true) ||
                sender.contains("EquityBank", ignoreCase = true)

    override fun parse(sender: String, body: String): ParsedSms? {
        val balance = BAL.find(body)?.groupValues?.get(1)?.toAmount()

        DEBIT.find(body)?.let { m ->
            val party = PAYEE.find(body)?.groupValues?.get(1) ?: "Unknown"
            return ParsedSms(
                amount = m.groupValues[2].toAmount(),
                type = TransactionType.OUTGOING,
                partyRaw = party,
                partyName = normalizeName(party),
                service = "Equity Bank",
                reference = null,
                balance = balance,
                timestamp = LocalDateTime.now(),
                rawBody = body
            )
        }

        CREDIT.find(body)?.let { m ->
            val party = PAYER.find(body)?.groupValues?.get(1) ?: "Unknown"
            return ParsedSms(
                amount = m.groupValues[2].toAmount(),
                type = TransactionType.INCOMING,
                partyRaw = party,
                partyName = normalizeName(party),
                service = "Equity Bank",
                reference = null,
                balance = balance,
                timestamp = LocalDateTime.now(),
                rawBody = body
            )
        }

        return null
    }
}

// ─── KCB Parser ───────────────────────────────────────────────────────────────

class KcbParser : SmsParser {

    companion object {
        private val DEBIT = Regex(
            """KES\s*([\d,]+(?:\.\d{2})?)\s+debited\s+from\s+account""",
            RegexOption.IGNORE_CASE
        )
        private val CREDIT = Regex(
            """KES\s*([\d,]+(?:\.\d{2})?)\s+credited\s+to\s+account""",
            RegexOption.IGNORE_CASE
        )
        private val PARTY = Regex("""(?:to|from)\s+(.+?)[,.]""", RegexOption.IGNORE_CASE)
        private val BAL = Regex("""balance\s+is\s+KES\s*([\d,]+(?:\.\d{2})?)""", RegexOption.IGNORE_CASE)
    }

    override fun canParse(sender: String, body: String): Boolean =
        sender.contains("KCB", ignoreCase = true)

    override fun parse(sender: String, body: String): ParsedSms? {
        val balance = BAL.find(body)?.groupValues?.get(1)?.toAmount()
        val party = PARTY.find(body)?.groupValues?.get(1)?.let { normalizeName(it) } ?: "KCB"

        DEBIT.find(body)?.let { m ->
            return ParsedSms(
                amount = m.groupValues[1].toAmount(),
                type = TransactionType.OUTGOING,
                partyRaw = party,
                partyName = party,
                service = "KCB Bank",
                reference = null,
                balance = balance,
                timestamp = LocalDateTime.now(),
                rawBody = body
            )
        }
        CREDIT.find(body)?.let { m ->
            return ParsedSms(
                amount = m.groupValues[1].toAmount(),
                type = TransactionType.INCOMING,
                partyRaw = party,
                partyName = party,
                service = "KCB Bank",
                reference = null,
                balance = balance,
                timestamp = LocalDateTime.now(),
                rawBody = body
            )
        }
        return null
    }
}

// ─── NCBA Parser ──────────────────────────────────────────────────────────────

class NcbaParser : SmsParser {
    companion object {
        private val DEBIT = Regex("""Debit\s+KES\s+([\d,]+(?:\.\d{2})?)""", RegexOption.IGNORE_CASE)
        private val CREDIT = Regex("""Credit\s+KES\s+([\d,]+(?:\.\d{2})?)""", RegexOption.IGNORE_CASE)
        private val BAL = Regex("""Avail\s+Bal\s+KES\s+([\d,]+(?:\.\d{2})?)""", RegexOption.IGNORE_CASE)
    }

    override fun canParse(sender: String, body: String): Boolean =
        sender.contains("NCBA", ignoreCase = true)

    override fun parse(sender: String, body: String): ParsedSms? {
        val balance = BAL.find(body)?.groupValues?.get(1)?.toAmount()
        DEBIT.find(body)?.let {
            return ParsedSms(it.groupValues[1].toAmount(), TransactionType.OUTGOING,
                "NCBA", "NCBA", "NCBA Bank", null, balance, LocalDateTime.now(), body)
        }
        CREDIT.find(body)?.let {
            return ParsedSms(it.groupValues[1].toAmount(), TransactionType.INCOMING,
                "NCBA", "NCBA", "NCBA Bank", null, balance, LocalDateTime.now(), body)
        }
        return null
    }
}

// ─── Generic Bank Parser (fallback) ──────────────────────────────────────────

class GenericBankParser : SmsParser {
    companion object {
        private val AMOUNT = Regex("""(?:KES|KSh|Ksh)\s*([\d,]+(?:\.\d{2})?)""")
        private val DEBIT_WORDS = listOf("debit", "sent", "paid", "withdrawn", "charged")
        private val CREDIT_WORDS = listOf("credit", "received", "deposited", "top up")
    }

    override fun canParse(sender: String, body: String): Boolean =
        AMOUNT.containsMatchIn(body)

    override fun parse(sender: String, body: String): ParsedSms? {
        val amount = AMOUNT.find(body)?.groupValues?.get(1)?.toAmount() ?: return null
        val lowerBody = body.lowercase()
        val type = when {
            DEBIT_WORDS.any { lowerBody.contains(it) } -> TransactionType.OUTGOING
            CREDIT_WORDS.any { lowerBody.contains(it) } -> TransactionType.INCOMING
            else -> return null
        }
        return ParsedSms(
            amount = amount,
            type = type,
            partyRaw = sender,
            partyName = normalizeName(sender),
            service = sender,
            reference = null,
            balance = null,
            timestamp = LocalDateTime.now(),
            rawBody = body
        )
    }
}

// ─── Category Guesser ─────────────────────────────────────────────────────────

object CategoryGuesser {
    private val KEYWORDS = mapOf(
        Category.FOOD to listOf(
            "naivas", "quickmart", "carrefour", "kfc", "java house", "mcdonalds",
            "mama mboga", "restaurant", "cafe", "pizza", "chicken inn", "artcaffe",
            "food", "grocery", "supermarket", "eatery", "hotel", "canteen"
        ),
        Category.TRANSPORT to listOf(
            "uber", "bolt", "little", "matatu", "bus", "kenya airways", "jambojet",
            "safarilink", "taxi", "fuel", "petrol", "shell", "total energies",
            "rubis", "boda boda", "tuk tuk", "parking"
        ),
        Category.AIRTIME_DATA to listOf(
            "safaricom", "airtel", "telkom", "airtime", "data bundle", "internet bundle"
        ),
        Category.BILLS to listOf(
            "kplc", "kenya power", "nairobi water", "dstv", "showmax", "netflix",
            "zuku", "faiba", "safaricom home", "electricity", "water bill", "nhif",
            "nssf", "rent", "insurance", "county"
        ),
        Category.RENT to listOf("rent", "landlord", "house"),
        Category.SHOPPING to listOf(
            "jumia", "amazon", "copia", "kilimall", "jiji", "pigiame",
            "fashion", "clothes", "shoes", "accessories", "beauty"
        ),
        Category.TRANSFERS to listOf(
            "send", "transfer", "lipa", "pay"
        )
    )

    fun guess(partyName: String, rawBody: String = ""): Category {
        val lower = "$partyName $rawBody".lowercase()
        return KEYWORDS.entries
            .firstOrNull { (_, keywords) -> keywords.any { lower.contains(it) } }
            ?.key ?: Category.OTHER
    }
}

// ─── Merchant name normalizer ─────────────────────────────────────────────────

// Known aliases: maps variants → canonical name
private val MERCHANT_ALIASES = mapOf(
    "naivas limited" to "Naivas",
    "naivas supermarket" to "Naivas",
    "quickmart ltd" to "Quickmart",
    "carrefour kenya" to "Carrefour",
    "kfc kenya" to "KFC",
    "java house" to "Java House",
    "uber kenya" to "Uber",
    "safaricom plc" to "Safaricom",
    "safaricom limited" to "Safaricom",
    "kenya power" to "Kenya Power (KPLC)",
    "kplc" to "Kenya Power (KPLC)",
    "nairobi water" to "Nairobi Water",
    "agent withdrawal" to "Agent Withdrawal",
    "safaricom airtime" to "Safaricom Airtime",
)

fun normalizeName(raw: String): String {
    val cleaned = raw.trim().lowercase()
    // Check alias map
    MERCHANT_ALIASES[cleaned]?.let { return it }

    // Title case
    return cleaned
        .split(" ")
        .filter { it.isNotBlank() }
        .joinToString(" ") { word ->
            word.replaceFirstChar { it.uppercase() }
        }
}

// Extension to convert "1,250.00" → 1250.0
fun String.toAmount(): Double =
    this.replace(",", "").trim().toDoubleOrNull() ?: 0.0
