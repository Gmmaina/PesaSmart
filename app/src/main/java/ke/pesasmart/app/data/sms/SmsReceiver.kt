package ke.pesasmart.app.data.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import ke.pesasmart.app.domain.model.Transaction
import ke.pesasmart.app.domain.repository.SenderRepository
import ke.pesasmart.app.domain.repository.TransactionRepository
import kotlinx.coroutines.*
import javax.inject.Inject

@AndroidEntryPoint
class SmsReceiver : BroadcastReceiver() {

    @Inject
    lateinit var transactionRepository: TransactionRepository

    @Inject
    lateinit var senderRepository: SenderRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val pendingResult = goAsync()
        scope.launch {
            try {
                val allowedSenders = senderRepository.getSendersSync()
                    .filter { it.isEnabled }
                    .map { it.sender.lowercase() }

                for (sms in messages) {
                    val sender = sms.originatingAddress ?: continue
                    val body = sms.messageBody ?: continue

                    Log.d("SmsReceiver", "Received SMS from $sender: ${body.take(20)}...")

                    // Only process allowed senders
                    if (allowedSenders.none { sender.lowercase().contains(it) }) {
                        Log.d("SmsReceiver", "Sender $sender not in allowed list ($allowedSenders)")
                        continue
                    }

                    val parsed = SmsParserFactory.parse(sender, body)
                    if (parsed == null) {
                        Log.d("SmsReceiver", "Failed to parse SMS from $sender")
                        continue
                    }

                    // Skip if already saved (by reference)
                    if (parsed.reference != null &&
                        transactionRepository.existsByReference(parsed.reference)) {
                        Log.d("SmsReceiver", "Duplicate ref ${parsed.reference}, skipping")
                        continue
                    }

                    val transaction = Transaction(
                        amount = parsed.amount,
                        type = parsed.type,
                        timestamp = parsed.timestamp,
                        category = CategoryGuesser.guess(parsed.partyName, parsed.rawBody),
                        partyName = parsed.partyName,
                        partyRaw = parsed.partyRaw,
                        service = parsed.service,
                        reference = parsed.reference,
                        balance = parsed.balance,
                        smsSender = sender,
                        smsBody = body
                    )

                    transactionRepository.insert(transaction)
                    Log.d("SmsReceiver", "Saved transaction: ${parsed.partyName} ${parsed.amount}")
                }
            } catch (e: Exception) {
                Log.e("SmsReceiver", "Error processing SMS", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

// ─── SMS Inbox Repository (for historical import) ─────────────────────────────

class SmsInboxRepository {

    data class SmsMessage(
        val sender: String,
        val body: String,
        val timestampMs: Long
    )

    fun queryInbox(context: Context, allowedSenders: List<String>, sinceMs: Long): List<SmsMessage> {
        val messages = mutableListOf<SmsMessage>()
        val cursor = context.contentResolver.query(
            android.net.Uri.parse("content://sms/inbox"),
            arrayOf("address", "body", "date"),
            "date > ?",
            arrayOf(sinceMs.toString()),
            "date DESC"
        ) ?: return messages

        cursor.use {
            while (it.moveToNext()) {
                val sender = it.getString(0) ?: continue
                val body = it.getString(1) ?: continue
                val date = it.getLong(2)

                // Check against allowed senders
                if (allowedSenders.none { allowed ->
                        sender.lowercase().contains(allowed.lowercase())
                    }) continue

                messages.add(SmsMessage(sender, body, date))
            }
        }
        return messages
    }
}
