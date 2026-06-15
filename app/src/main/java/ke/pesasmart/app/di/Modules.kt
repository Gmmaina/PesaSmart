package ke.pesasmart.app.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ke.pesasmart.app.data.local.dao.*
import ke.pesasmart.app.data.local.db.PesaDatabase
import ke.pesasmart.app.data.repository.*
import ke.pesasmart.app.domain.repository.*
import ke.pesasmart.app.security.CryptoManager
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory
import javax.inject.Singleton

import ke.pesasmart.app.data.export.ExportManager

// ─── Database module ──────────────────────────────────────────────────────────

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun providePesaDatabase(
        @ApplicationContext context: Context
    ): PesaDatabase {
        SQLiteDatabase.loadLibs(context)
        val passphrase = CryptoManager.getDatabasePassphrase(context)
        val factory = SupportFactory(passphrase)

        return Room.databaseBuilder(
            context,
            PesaDatabase::class.java,
            "pesa_secure.db"
        )
            .openHelperFactory(factory)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideTransactionDao(db: PesaDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideBudgetDao(db: PesaDatabase): BudgetDao = db.budgetDao()

    @Provides
    fun provideAllowedSenderDao(db: PesaDatabase): AllowedSenderDao = db.allowedSenderDao()
}

// ─── Repository bindings ──────────────────────────────────────────────────────

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindTransactionRepo(
        impl: TransactionRepositoryImpl
    ): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindBudgetRepo(
        impl: BudgetRepositoryImpl
    ): BudgetRepository

    @Binds
    @Singleton
    abstract fun bindSenderRepo(
        impl: SenderRepositoryImpl
    ): SenderRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepo(
        impl: PreferencesRepositoryImpl
    ): PreferencesRepository
}
