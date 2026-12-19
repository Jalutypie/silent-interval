package com.silentinterval.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TimerService : Service() {

    companion object {
        const val ACTION_START = "com.silentinterval.timer.START"
        const val ACTION_STOP = "com.silentinterval.timer.STOP"
        const val EXTRA_PLAN = "plan"
        const val EXTRA_LOOP = "loop"
        const val EXTRA_LOUD = "loud"
        private const val CHANNEL_ID = "timer"
        private const val NOTIFICATION_ID = 1
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val plan = intent.getIntArrayExtra(EXTRA_PLAN)?.toList().orEmpty()
                val loop = intent.getBooleanExtra(EXTRA_LOOP, false)
                val loud = intent.getBooleanExtra(EXTRA_LOUD, false)
                if (plan.isNotEmpty()) startTimer(plan, loop, loud) else stopSelf()
            }
            ACTION_STOP -> endTimer(completed = false)
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startTimer(plan: List<Int>, loop: Boolean, loud: Boolean) {
        job?.cancel()
        TimerState.plan = plan
        TimerState.currentIndex = 0
        TimerState.remaining = plan[0]
        TimerState.round = 1
        TimerState.finished = false
        TimerState.running = true

        createChannel()
        goForeground(buildNotification("Starting…"))

        job = scope.launch {
            var round = 1
            do {
                TimerState.round = round
                // Re-acquired every round so a looping timer never holds an endless lock.
                acquireWakeLock(plan.sum() * 1000L + 60_000L)

                for (i in plan.indices) {
                    TimerState.currentIndex = i
                    val end = SystemClock.elapsedRealtime() + plan[i] * 1000L
                    var lastShown = -1
                    while (true) {
                        val left = ((end - SystemClock.elapsedRealtime() + 999) / 1000).toInt()
                            .coerceAtLeast(0)
                        TimerState.remaining = left
                        if (left != lastShown) {
                            lastShown = left
                            updateNotification(statusText(loop, round, i, plan.size, left))
                        }
                        if (left <= 0) break
                        delay(200)
                    }
                    ChimePlayer.play(loud)
                }
                round++
            } while (loop)

            delay(2500) // let the last chime finish before the service stops
            endTimer(completed = true)
        }
    }

    private fun statusText(loop: Boolean, round: Int, i: Int, count: Int, left: Int): String {
        val prefix = if (loop) "Round $round · " else ""
        return "${prefix}Interval ${i + 1} of $count · ${formatTime(left)} left"
    }

    private fun endTimer(completed: Boolean) {
        job?.cancel()
        job = null
        TimerState.running = false
        TimerState.finished = completed
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun goForeground(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, n)
        }
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Timer", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, TimerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Silent Interval")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        releaseWakeLock()
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "silentinterval:timer")
            .apply { acquire(timeoutMs) }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        TimerState.running = false
        super.onDestroy()
    }
}
