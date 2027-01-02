package runee.`fun`.autosync.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DriveAccountEntity::class,
        MirrorJobEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class SyncDatabase : RoomDatabase() {
    abstract fun driveAccountDao(): DriveAccountDao
    abstract fun mirrorJobDao(): MirrorJobDao

    companion object {
        /** v2 -> v3: tabel log dihapus. Akun Drive tidak disentuh. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS sync_logs")
            }
        }

        /** v3 -> v4: tabel keadaan sync dua arah. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sync_state` (" +
                        "`sourceKey` TEXT NOT NULL, `path` TEXT NOT NULL, " +
                        "`localHash` TEXT, `remoteHash` TEXT, `remoteRef` TEXT, " +
                        "PRIMARY KEY(`sourceKey`, `path`))"
                )
            }
        }

        /** Hapus tabel sinkron lama tanpa mengubah akun atau token tersimpan. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS sync_state")
            }
        }

        /** v5 -> v6: tabel auto sync mirror. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `mirror_jobs` (" +
                        "`jobKey` TEXT NOT NULL, `email` TEXT NOT NULL, `parentRef` TEXT NOT NULL, " +
                        "`parentTitle` TEXT NOT NULL, `folderName` TEXT NOT NULL, `treeUri` TEXT NOT NULL, " +
                        "`intervalHours` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, " +
                        "`lastRunAt` INTEGER NOT NULL, `lastResult` TEXT NOT NULL, " +
                        "PRIMARY KEY(`jobKey`))"
                )
            }
        }

        /** v6 -> v7: urutan repo historis (dipertahankan untuk rantai migrasi). */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `github_repos` ADD COLUMN `pushedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v7 -> v8: hapus kolom log (lastRunAt, lastResult) dari mirror_jobs. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `mirror_jobs_new` (" +
                        "`jobKey` TEXT NOT NULL, `email` TEXT NOT NULL, `parentRef` TEXT NOT NULL, " +
                        "`parentTitle` TEXT NOT NULL, `folderName` TEXT NOT NULL, `treeUri` TEXT NOT NULL, " +
                        "`intervalHours` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`jobKey`))"
                )
                db.execSQL(
                    "INSERT INTO `mirror_jobs_new` (`jobKey`, `email`, `parentRef`, `parentTitle`, `folderName`, `treeUri`, `intervalHours`, `enabled`) " +
                        "SELECT `jobKey`, `email`, `parentRef`, `parentTitle`, `folderName`, `treeUri`, `intervalHours`, `enabled` FROM `mirror_jobs`"
                )
                db.execSQL("DROP TABLE `mirror_jobs`")
                db.execSQL("ALTER TABLE `mirror_jobs_new` RENAME TO `mirror_jobs`")
            }
        }

        /** v8 -> v9: fitur GitHub dihapus; tabel github_repos dan github_accounts dihapus. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `github_repos`")
                db.execSQL("DROP TABLE IF EXISTS `github_accounts`")
            }
        }

        @Volatile
        private var instance: SyncDatabase? = null

        fun getInstance(context: Context): SyncDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SyncDatabase::class.java,
                    "sync_bebas.db"
                ).addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
