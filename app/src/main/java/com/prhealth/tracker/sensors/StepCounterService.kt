package com.prhealth.tracker.sensors

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.prhealth.tracker.data.DailyActivity
import com.prhealth.tracker.data.HealthDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

class StepCounterService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var stepSensor: Sensor? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs by lazy { getSharedPreferences("step_sensor_state", Context.MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, notification("Waiting for step sensor"))
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (stepSensor == null) {
            updateNotification("This device does not provide a step-counter sensor")
        } else {
            sensorManager.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onSensorChanged(event: SensorEvent?) {
        val raw = event?.values?.firstOrNull()?.toLong() ?: return
        val today = LocalDate.now().toString()
        val oldDate = prefs.getString("date", null)
        var base = prefs.getLong("base", -1L)
        var offset = prefs.getInt("offset", 0)
        val lastRaw = prefs.getLong("last_raw", -1L)

        if (oldDate != today || base < 0L) {
            base = raw
            offset = 0
        } else if (lastRaw >= 0L && raw < lastRaw) {
            // Sensor total can reset after a reboot; preserve today's accumulated steps.
            offset += (lastRaw - base).coerceAtLeast(0L).toInt()
            base = raw
        }

        val steps = (offset + (raw - base).coerceAtLeast(0L).toInt()).coerceAtLeast(0)
        prefs.edit().putString("date", today).putLong("base", base)
            .putInt("offset", offset).putLong("last_raw", raw).apply()

        scope.launch {
            val dao = HealthDatabase.get(applicationContext).healthDao()
            val distance = steps * 0.00075
            val calories = (steps * 0.04).toInt()
            dao.saveDay(DailyActivity(today, steps, distance, calories))
        }
        updateNotification("$steps steps today")
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onDestroy() {
        sensorManager.unregisterListener(this)
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Step tracking", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(message: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Offline Health Tracker")
            .setContentText(message)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(message))
    }

    companion object {
        const val CHANNEL_ID = "step_tracking"
        const val NOTIFICATION_ID = 41
    }
}
