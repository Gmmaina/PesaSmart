package ke.pesasmart.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import ke.pesasmart.app.worker.SmsSyncWorker
import javax.inject.Inject

@HiltAndroidApp
class PesaSmartApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        SmsSyncWorker.schedulePeriodicSync(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            // Budget alert channel
            NotificationChannel(
                CHANNEL_BUDGET,
                "Budget Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when you approach or exceed your budget"
                manager.createNotificationChannel(this)
            }

            // New transaction channel
            NotificationChannel(
                CHANNEL_TRANSACTIONS,
                "Transaction Detected",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications when a new transaction is detected from SMS"
                manager.createNotificationChannel(this)
            }
        }
    }

    companion object {
        const val CHANNEL_BUDGET = "pesa_budget_alerts"
        const val CHANNEL_TRANSACTIONS = "pesa_transactions"
    }
}
