package com.sd.nithyadharma.dao

import android.content.Context
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.sd.nithyadharma.model.TempleItem
import java.io.File

@Database(entities = [TempleItem::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun templeDao(): TempleDao

    companion object {
        private const val TAG = "AppDatabase"
        private const val DATABASE_NAME = "ndmobile.db"
        private const val PREF_NAME = "db_nuke_prefs"
        private const val KEY_LAST_VERSION = "last_version_code"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): AppDatabase {
            nukeIfNewRelease(appContext)

            return Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                DATABASE_NAME
            )
                .createFromAsset(DATABASE_NAME)
                .build().also {
                    Log.d(TAG, "Database instance created/retrieved: $DATABASE_NAME")
                }
        }

        private fun nukeIfNewRelease(context: Context) {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val currentVersion = try {
                val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                PackageInfoCompat.getLongVersionCode(packageInfo)
            } catch (e: Exception) {
                Log.e(TAG, "Unable to read package version for DB check", e)
                return
            }

//            val lastVersion = prefs.getLong(KEY_LAST_VERSION, 0L)
            // Safely read lastVersion even if older app versions stored it as an Int
            val lastVersion: Long = when (val raw = prefs.all[KEY_LAST_VERSION]) {
                is Long -> raw
                is Int -> raw.toLong()
                is Number -> raw.toLong()
                is String -> raw.toLongOrNull() ?: 0L
                else -> 0L
            }

            if (currentVersion > lastVersion) {
                val dbFile = context.getDatabasePath(DATABASE_NAME)
                val targets = listOfNotNull(
                    dbFile,
                    dbFile?.let { File(it.absolutePath + "-shm") },
                    dbFile?.let { File(it.absolutePath + "-wal") },
                    dbFile?.let { File(it.absolutePath + "-journal") }
                )

                targets.forEach { file ->
                    try {
                        if (file.exists() && !file.delete()) {
                            Log.w(TAG, "Failed to delete DB file: ${file.absolutePath}")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error deleting DB file: ${file.absolutePath}", e)
                    }
                }

                prefs.edit().putLong(KEY_LAST_VERSION, currentVersion).apply()
                Log.w(TAG, "Nuked DB for release v$currentVersion; fresh copy from assets incoming")
            }
        }
    }
}
