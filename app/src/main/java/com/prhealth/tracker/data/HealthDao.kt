package com.prhealth.tracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthDao {
    @Query("SELECT * FROM daily_activity WHERE date = :date LIMIT 1")
    fun observeDay(date: String): Flow<DailyActivity?>

    @Query("SELECT * FROM daily_activity WHERE date = :date LIMIT 1")
    suspend fun getDay(date: String): DailyActivity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDay(day: DailyActivity)

    @Query("SELECT * FROM daily_activity ORDER BY date DESC LIMIT 30")
    fun observeRecentDays(): Flow<List<DailyActivity>>

    @Insert
    suspend fun addHealthRecord(record: HealthRecord)

    @Query("SELECT * FROM health_records ORDER BY recordedAt DESC LIMIT 100")
    fun observeHealthRecords(): Flow<List<HealthRecord>>

    @Insert
    suspend fun addLifestyleRecord(record: LifestyleRecord)

    @Query("SELECT * FROM lifestyle_records ORDER BY recordedAt DESC LIMIT 100")
    fun observeLifestyleRecords(): Flow<List<LifestyleRecord>>
}
