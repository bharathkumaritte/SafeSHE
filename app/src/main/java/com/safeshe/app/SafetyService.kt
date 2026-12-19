package com.safeshe.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlin.math.sqrt

/**
 * Foreground service that
 *  - listens for a shake gesture (3 hard shakes) and sounds a siren, and
 *  - after PANIC, texts live location to every emergency contact until "I'm safe".
 */
class SafetyService : Service(), SensorEventListener {

    companion object {
        const val ACTION_SHAKE_ON = "com.safeshe.app.SHAKE_ON"
        const val ACTION_SHAKE_OFF = "com.safeshe.app.SHAKE_OFF"
        const val ACTION_PANIC = "com.safeshe.app.PANIC"
        const val ACTION_SAFE = "com.safeshe.app.SAFE"
        const val DEFAULT_MESSAGE = "HELP! I am in danger and need immediate help."
        private const val CHANNEL = "safeshe_alerts"
        private const val NOTIF_ID = 42

        fun send(ctx: Context, action: String) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, SafetyService::class.java).setAction(action))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("safeshe", MODE_PRIVATE) }
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private lateinit var sensors: SensorManager
    private var shakeOn = false
    private var alertOn = false
    private var sentAny = false
    private var player: MediaPlayer? = null
    private var shakeCount = 0
    private var firstShakeAt = 0L
    private var lastShakeAt = 0L

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(r: LocationResult) {
            r.lastLocation?.let { sendLocation(it) }
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        sensors = getSystemService(SENSOR_SERVICE) as SensorManager
        createChannel()
        shakeOn = prefs.getBoolean("shake_on", false)
        if (shakeOn) registerShake()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        updateForeground() // must be called promptly after startForegroundService
        when (intent?.action) {
            ACTION_SHAKE_ON -> { shakeOn = true; prefs.edit().putBoolean("shake_on", true).apply(); registerShake() }
            ACTION_SHAKE_OFF -> {
                shakeOn = false; prefs.edit().putBoolean("shake_on", false).apply()
                sensors.unregisterListener(this); stopSiren()
            }
            ACTION_PANIC -> startAlert()
            ACTION_SAFE -> { stopAlert(); stopSiren() }
        }
        updateForeground()
        if (!shakeOn && !alertOn) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        sensors.unregisterListener(this)
        fused.removeLocationUpdates(locationCallback)
        handler.removeCallbacksAndMessages(null)
        stopSiren()
        super.onDestroy()
    }

    // ---------- shake detection ----------
    private fun registerShake() {
        sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensors.unregisterListener(this)
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onSensorChanged(e: SensorEvent) {
        val g = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) /
                SensorManager.GRAVITY_EARTH
        if (g < 2.7f) return
        val now = System.currentTimeMillis()
        if (now - lastShakeAt < 300) return
        lastShakeAt = now
        if (now - firstShakeAt > 2000) { shakeCount = 0; firstShakeAt = now }
        shakeCount++
        if (shakeCount >= 3) { shakeCount = 0; startSiren() }
    }

    override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}

    // ---------- siren ----------
    private fun startSiren() {
        if (player != null) return
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val am = getSystemService(AUDIO_SERVICE) as AudioManager
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                setDataSource(this@SafetyService, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            player = null
        }
        updateForeground()
    }

    private fun stopSiren() {
        player?.let { try { it.stop() } catch (_: Exception) {}; it.release() }
        player = null
        updateForeground()
    }

    // ---------- live location SMS ----------
    @SuppressLint("MissingPermission")
    private fun startAlert() {
        if (alertOn) return
        alertOn = true
        sentAny = false
        val interval = prefs.getInt("interval_sec", 30).coerceAtLeast(10) * 1000L
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, interval)
            .setMinUpdateIntervalMillis(interval).build()
        try {
            fused.requestLocationUpdates(req, locationCallback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            // no location permission: still send the SOS text below
        }
        // If no GPS fix arrives quickly (e.g. indoors) still tell the contacts.
        handler.postDelayed({
            if (alertOn && !sentAny) {
                sentAny = true
                sendText("${message()} (My location is not available yet.)")
            }
        }, 15_000)
    }

    private fun stopAlert() {
        if (!alertOn) return
        alertOn = false
        fused.removeLocationUpdates(locationCallback)
        handler.removeCallbacksAndMessages(null)
        sendText("I am safe now. Thank you. Please ignore my earlier alert messages.")
    }

    private fun message() = prefs.getString("alert_msg", DEFAULT_MESSAGE) ?: DEFAULT_MESSAGE

    private fun sendLocation(l: Location) {
        sentAny = true
        sendText("${message()}\nLocation: https://maps.google.com/?q=${l.latitude},${l.longitude}")
    }

    @Suppress("DEPRECATION")
    private fun smsManager(): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) getSystemService(SmsManager::class.java) else SmsManager.getDefault()

    private fun sendText(body: String) {
        val sms = smsManager()
        ContactStore.load(this).forEach { c ->
            try {
                sms.sendMultipartTextMessage(c.phone, null, sms.divideMessage(body), null, null)
            } catch (_: Exception) {
            }
        }
    }

    // ---------- notification ----------
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "SafeSHE protection", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val text = when {
            alertOn -> "Emergency alert active: sharing your location"
            player != null -> "Siren is sounding"
            else -> "Shake-to-siren is on"
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("SafeSHE")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
        if (alertOn || player != null) {
            val i = Intent(this, SafetyService::class.java).setAction(ACTION_SAFE)
            val pi = if (Build.VERSION.SDK_INT >= 26)
                PendingIntent.getForegroundService(this, 1, i, PendingIntent.FLAG_IMMUTABLE)
            else PendingIntent.getService(this, 1, i, PendingIntent.FLAG_IMMUTABLE)
            b.addAction(0, "I'm safe", pi)
        }
        return b.build()
    }

    private fun updateForeground() {
        try {
            startForeground(NOTIF_ID, buildNotification())
        } catch (e: Exception) {
            stopSelf()
        }
    }
}
