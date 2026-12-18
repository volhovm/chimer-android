package dev.volhovm.chimer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager

/**
 * Plays the bell. Each strike starts [STRIKE_INTERVAL_MS] after the previous one, and the sounds overlap like the strikes
 * of a real bell. The sound uses the alarm stream, so the alarm volume controls it and it plays in silent mode.
 */
class BellService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val players = mutableSetOf<MediaPlayer>()
    private var pendingStrikes = 0
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private lateinit var audio: AudioManager
    private lateinit var wakeLock: PowerManager.WakeLock

    override fun onCreate() {
        super.onCreate()
        // No audio focus: Android 15 denies it to a foreground service that an alarm started. The bell plays over music.
        audio = getSystemService(AudioManager::class.java)
        wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "chimer:bell")
            .apply { setReferenceCounted(false) }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Bell", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Chime")
            .build()
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        val strikes = intent?.getIntExtra(EXTRA_STRIKES, 1) ?: 1
        // The timeout is a safety limit only: onDestroy() releases the lock after the last strike.
        wakeLock.acquire(strikes * STRIKE_INTERVAL_MS + 60_000L)
        repeat(strikes) { i ->
            pendingStrikes++
            handler.postDelayed({
                pendingStrikes--
                strike()
            }, i * STRIKE_INTERVAL_MS)
        }
        return START_NOT_STICKY
    }

    private fun strike() {
        val player = MediaPlayer.create(this, R.raw.bell, attributes, audio.generateAudioSessionId())
        if (player == null) {
            finishIfDone()
            return
        }
        players += player
        player.setOnCompletionListener {
            players -= it
            it.release()
            finishIfDone()
        }
        player.start()
    }

    private fun finishIfDone() {
        if (pendingStrikes > 0 || players.isNotEmpty()) return
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        players.forEach { it.release() }
        players.clear()
        if (wakeLock.isHeld) wakeLock.release()
        super.onDestroy()
    }

    companion object {
        const val STRIKE_INTERVAL_MS = 5_000L
        private const val EXTRA_STRIKES = "strikes"
        private const val CHANNEL = "bell"
        private const val NOTIFICATION_ID = 1

        fun ring(context: Context, strikes: Int) {
            context.startForegroundService(Intent(context, BellService::class.java).putExtra(EXTRA_STRIKES, strikes))
        }
    }
}
