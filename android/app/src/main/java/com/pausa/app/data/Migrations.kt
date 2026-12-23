package com.pausa.app.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit Room migrations. Never use fallbackToDestructiveMigration: it wipes user data.
 * Every schema version bump must add a Migration here and export the schema JSON.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS index_pause_logs_reminderId ON pause_logs(reminderId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_pause_logs_atEpochMs ON pause_logs(atEpochMs)")
    }
}

object Migrations {
    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
