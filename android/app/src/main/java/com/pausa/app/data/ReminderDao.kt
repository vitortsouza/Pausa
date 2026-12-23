package com.pausa.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY builtin DESC, title ASC")
    fun observeAll(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getById(id: String): Reminder?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: Reminder)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(reminders: List<Reminder>)

    @Update
    suspend fun update(reminder: Reminder)

    @Query("DELETE FROM reminders WHERE id NOT IN (:ids)")
    suspend fun deleteNotIn(ids: List<String>)

    @Query("DELETE FROM pause_logs")
    suspend fun deleteAllLogs()

    @Insert
    suspend fun insertLogs(logs: List<PauseLog>)

    @Query("SELECT * FROM pause_logs WHERE atEpochMs >= :since ORDER BY atEpochMs DESC LIMIT 5000")
    suspend fun getLogsSince(since: Long): List<PauseLog>

    @Query("SELECT * FROM pause_logs WHERE atEpochMs >= :since ORDER BY atEpochMs ASC")
    fun observeLogsSince(since: Long): Flow<List<PauseLog>>

    @Transaction
    suspend fun restore(reminders: List<Reminder>, ids: List<String>, logs: List<PauseLog> = emptyList()) {
        deleteNotIn(ids)
        reminders.forEach { upsert(it) }
        deleteAllLogs()
        if (logs.isNotEmpty()) insertLogs(logs)
    }

    @Query("DELETE FROM reminders WHERE id = :id AND builtin = 0")
    suspend fun deleteCustom(id: String)

    @Query("DELETE FROM pause_logs WHERE reminderId = :id")
    suspend fun deleteLogsFor(id: String)

    @Insert
    suspend fun insertLog(log: PauseLog)

    @Query("SELECT COUNT(*) FROM pause_logs WHERE action = 'DONE' AND atEpochMs >= :startOfDayMs")
    fun observeTodayDoneCount(startOfDayMs: Long): Flow<Int>
}
