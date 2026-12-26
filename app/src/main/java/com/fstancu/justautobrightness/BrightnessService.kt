package com.fstancu.justautobrightness

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import kotlin.math.abs

class BrightnessService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var lightSensor: Sensor? = null
    private val handler = Handler(Looper.getMainLooper())

    private var lastAppliedBrightness: Int = -1
    private var pendingTarget: Int = -1
    private var animator: ValueAnimator? = null
    private var curvePoints: List<BrightnessCurve.Point> = emptyList()

    private val dimRunnable = Runnable {
        if (pendingTarget in 1..255) {
            animateTo(pendingTarget)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> startListening()
                Intent.ACTION_SCREEN_OFF -> stopListening()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

        createNotificationChannel()
        startForeground(1, buildNotification(getString(R.string.service_running)))

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(screenReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        curvePoints = BrightnessCurve.parse(BrightnessCurve.loadRaw(this))
        if (Settings.System.canWrite(this)) {
            Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            lastAppliedBrightness = try {
                Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            } catch (e: Settings.SettingNotFoundException) {
                128
            }
        }

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (pm.isInteractive) {
            startListening()
        }
        return START_STICKY
    }

    private fun startListening() {
        lightSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun stopListening() {
        sensorManager.unregisterListener(this)
        handler.removeCallbacks(dimRunnable)
        animator?.cancel()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_LIGHT) return
        if (!Settings.System.canWrite(this)) return

        val lux = event.values[0]
        val target = BrightnessCurve.mapLuxToBrightness(lux, curvePoints)

        // Ignore small changes to reduce brightness fluctuation.
        if (lastAppliedBrightness != -1 && abs(target - lastAppliedBrightness) < 5) {
            handler.removeCallbacks(dimRunnable)
            return
        }

        if (target > lastAppliedBrightness) {
            // Increase brightness quickly when entering a brighter environment.
            handler.removeCallbacks(dimRunnable)
            animateTo(target)
        } else {
            // Delay dimming by two seconds to avoid reacting to passing shadows.
            pendingTarget = target
            handler.removeCallbacks(dimRunnable)
            handler.postDelayed(dimRunnable, 2000L)
        }
    }

    private fun animateTo(target: Int) {
        val start = if (lastAppliedBrightness in 1..255) lastAppliedBrightness else target
        lastAppliedBrightness = target

        animator?.cancel()
        animator = ValueAnimator.ofInt(start, target).apply {
            duration = 350L
            addUpdateListener { anim ->
                val value = anim.animatedValue as Int
                if (Settings.System.canWrite(this@BrightnessService)) {
                    Settings.System.putInt(
                        contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        value
                    )
                }
            }
            start()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onDestroy() {
        stopListening()
        unregisterReceiver(screenReceiver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            "brightness_channel",
            getString(R.string.app_name),
            NotificationManager.IMPORTANCE_LOW
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, "brightness_channel")
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_brightness)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }
}