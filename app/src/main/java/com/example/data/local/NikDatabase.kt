package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.security.KeystoreManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        ProjectEntity::class,
        NikRecordEntity::class,
        ActivityLogEntity::class,
        SettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NikDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun nikRecordDao(): NikRecordDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        private const val DB_NAME = "nik_checker_encrypted.db"

        @Volatile
        private var INSTANCE: NikDatabase? = null

        @Volatile
        var isEncryptionActive: Boolean = false
            private set

        fun getInstance(context: Context): NikDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildEncryptedDatabase(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }

        private fun buildEncryptedDatabase(context: Context): NikDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = KeystoreManager.getOrCreateDatabasePassphrase(context)
            val factory = SupportOpenHelperFactory(passphrase)
            isEncryptionActive = true
            return Room.databaseBuilder(
                context,
                NikDatabase::class.java,
                DB_NAME
            )
                .openHelperFactory(factory)
                .fallbackToDestructiveMigration(false)
                .build()
        }

        /**
         * In-memory database factory for deterministic Robolectric/JVM unit tests.
         */
        fun createInMemory(context: Context): NikDatabase {
            isEncryptionActive = false
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                NikDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }
}
