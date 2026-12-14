package com.prhealth.tracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_activity")
data class DailyActivity(
    @PrimaryKey val date: String,
    val steps: Int = 0,
    val distanceKm: Double = 0.0,
    val calories: Int = 0
)

@Entity(tableName = "health_records")
data class HealthRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordedAt: Long = System.currentTimeMillis(),
    val type: String,
    val value: String,
    val note: String = ""
)

@Entity(tableName = "lifestyle_records")
data class LifestyleRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordedAt: Long = System.currentTimeMillis(),
    val type: String,
    val amount: Double,
    val detail: String = ""
)
