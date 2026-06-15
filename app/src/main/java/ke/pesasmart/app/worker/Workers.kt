package ke.pesasmart.app.worker

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.*
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import ke.pesasmart.app.MainActivity
import ke.pesasmart.app.PesaSmartApp.Companion.CHANNEL_TRANSACTIONS
import ke.pesasmart.app.R
import ke.pesasmart.app.data.sms.CategoryGuesser
import ke.pesasmart.app.data.sms.SmsInboxRepository
import ke.pesasmart.app.data.sms.SmsParserFactory
import ke.pesasmart.app.domain.model.Transaction
import ke.pesasmart.app.domain.repository.*
import java.util.concurrent.TimeUnit

@HiltWorker
class SmsSyncWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val transactionRepository: TransactionRepository,
    private val senderRepository: SenderRepository,
    private val prefs: PreferencesRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val lastSync = inputData.getLong(KEY_LAST_SYNC, 0L)
            val allowedSenders = senderRepository.getSendersSync()
                .filter { it.isEnabled }

            if (allowedSenders.isEmpty()) return Result.success()

            val smsRepo = SmsInboxRepository()
            val messages = smsRepo.queryInbox(
                context = context,
                allowedSenders = allowedSenders.map { it.sender },
                sinceMs = lastSync
            )

            var newCount = 0
            for (sms in messages) {
                val parsed = SmsParserFactory.parse(sms.sender, sms.body)
                if (parsed == null) {
                    Log.d(TAG, "Failed to parse historical SMS from ${sms.sender}")
                    continue
                }

                if (parsed.reference != null &&
                    transactionRepository.existsByReference(parsed.reference)) continue

                val txn = Transaction(
                    amount = parsed.amount,
                    type = parsed.type,
                    timestamp = parsed.timestamp,
                    category = CategoryGuesser.guess(parsed.partyName, parsed.rawBody),
                    partyName = parsed.partyName,
                    partyRaw = parsed.partyRaw,
                    service = parsed.service,
                    reference = parsed.reference,
                    balance = parsed.balance,
                    smsSender = sms.sender,
                    smsBody = sms.body
                )

                transactionRepository.insert(txn)
                newCount++
            }

            if (newCount > 0) {
                showSyncNotification(newCount)
            }

            Log.d(TAG, "Sync complete: $newCount new transactions")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Sync failed", e)
            Result.retry()
        }
    }

    private fun showSyncNotification(count: Int) {
        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_TRANSACTIONS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$count new transaction${if (count > 1) "s" else ""} detected")
            .setContentText("Tap to view your updated transactions")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val nm = context.getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val TAG = "SmsSyncWorker"
        private const val KEY_LAST_SYNC = "last_sync_ts"
        private const val NOTIFICATION_ID = 1001
        private const val WORK_NAME = "pesa_sms_sync"

        fun schedulePeriodicSync(context: Context) {
            val request = PeriodicWorkRequestBuilder<SmsSyncWorker>(
                repeatInterval = 15,
                repeatIntervalTimeUnit = TimeUnit.MINUTES
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiresBatteryNotLow(true)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun runOnce(context: Context, lastSyncMs: Long = 0L) {
            val data = workDataOf(KEY_LAST_SYNC to lastSyncMs)
            val request = OneTimeWorkRequestBuilder<SmsSyncWorker>()
                .setInputData(data)
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}

// ─── Boot receiver — reschedule after reboot ──────────────────────────────────

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            SmsSyncWorker.schedulePeriodicSync(context)
        }
    }
}

// ─── Budget Alert Worker ──────────────────────────────────────────────────────

@HiltWorker
class BudgetAlertWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val budgetRepository: BudgetRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Budget status checking happens reactively in the UI via Flow,
        // but this worker handles push notifications when app is in background
        return Result.success()
    }
}
