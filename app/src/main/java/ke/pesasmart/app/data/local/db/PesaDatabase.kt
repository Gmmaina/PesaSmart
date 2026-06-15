package ke.pesasmart.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import ke.pesasmart.app.data.local.dao.*
import ke.pesasmart.app.data.local.entity.*
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory

@Database(
    entities = [
        TransactionEntity::class,
        BudgetEntity::class,
        AllowedSenderEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class PesaDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun allowedSenderDao(): AllowedSenderDao
}
