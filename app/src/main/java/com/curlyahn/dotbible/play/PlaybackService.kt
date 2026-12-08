package com.curlyahn.dotbible.play

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.curlyahn.dotbible.DotBibleApp
import com.curlyahn.dotbible.MainActivity
import com.curlyahn.dotbible.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 화면을 끄거나 다른 앱을 써도 계속 읽어주도록 붙잡아 두는 서비스.
 * 알림창 위쪽의 '미디어' 칸에 지금 읽는 곳과 [이전 장 · 재생/일시정지 · 다음 장] 버튼을 보여 줍니다.
 * 이어폰(버즈 등)의 재생·일시정지 버튼도 이 세션으로 들어옵니다.
 * 일시정지하면 알림은 남아 있어서(밀어서 지울 수 있음) 거기서 다시 재생할 수 있습니다.
 */
class PlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var session: MediaSessionCompat
    private val app get() = application as DotBibleApp
    private var foreground = false

    // 이어폰을 빼면 멈춤
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) app.player.pause()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "성경 읽어주기", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) }
        )
        ContextCompat.registerReceiver(
            this, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dotbible:reading").apply { setReferenceCounted(false) }

        session = MediaSessionCompat(this, "dotBible").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = app.player.resume()
                override fun onPause() = app.player.pause()
                override fun onSkipToNext() = app.player.nextChapter()
                override fun onSkipToPrevious() = app.player.previousChapter()
                override fun onStop() { app.player.pause(); close() }
            })
            setSessionActivity(openAppIntent())
            isActive = true
        }

        scope.launch {
            app.player.state.collect { s -> render(s.playing) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService 로 불렸으면 5초 안에 포그라운드가 되어야 하므로 먼저 올림
        val playing = app.player.state.value.playing
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(playing),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        )
        foreground = true
        if (intent?.action == ACTION_CLOSE) { app.player.pause(); close(); return START_NOT_STICKY }
        // 알림 버튼·이어폰 버튼 → 세션 콜백(onPlay/onPause/…)으로
        androidx.media.session.MediaButtonReceiver.handleIntent(session, intent)
        render(app.player.state.value.playing)
        return START_NOT_STICKY
    }

    /** 재생 중이면 포그라운드(계속 읽기), 멈추면 알림만 남김 */
    private fun render(playing: Boolean) {
        updateSession(playing)
        val n = buildNotification(playing)
        if (playing) {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, n,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            )
            foreground = true
            wakeLock?.let { if (!it.isHeld) it.acquire(6 * 60 * 60 * 1000L) }
        } else {
            if (foreground) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                foreground = false
            }
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, n)
            wakeLock?.let { if (it.isHeld) it.release() }
        }
    }

    private fun title(): String {
        val s = app.player.state.value
        val ref = s.ref ?: app.store.position.value.ref
        val verse = if (s.ref != null) s.verse else app.store.position.value.verse
        return app.bible.title(ref) + if (verse > 0) " ${verse}절" else ""
    }

    private fun updateSession(playing: Boolean) {
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title())
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "닷바이블 · 개역개정")
                .build()
        )
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_STOP
                )
                .setState(
                    if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                    PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1f
                )
                .build()
        )
    }

    private fun openAppIntent() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun buildNotification(playing: Boolean) = run {
        fun media(action: Long) = androidx.media.session.MediaButtonReceiver.buildMediaButtonPendingIntent(this, action)
        val close = PendingIntent.getService(
            this, 9, Intent(this, PlaybackService::class.java).setAction(ACTION_CLOSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title())
            .setContentText(if (playing) "닷바이블이 읽어드리는 중" else "잠시 멈춤 · 눌러서 이어 듣기")
            .setContentIntent(openAppIntent())
            .setDeleteIntent(close)          // 멈춘 알림을 밀어서 지우면 서비스도 끝
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "이전 장", media(PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS))
            .addAction(
                if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (playing) "일시정지" else "재생",
                media(if (playing) PlaybackStateCompat.ACTION_PAUSE else PlaybackStateCompat.ACTION_PLAY)
            )
            .addAction(android.R.drawable.ic_media_next, "다음 장", media(PlaybackStateCompat.ACTION_SKIP_TO_NEXT))
            .setStyle(
                MediaStyle().setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
                    .setShowCancelButton(true).setCancelButtonIntent(close)
            )
            .build()
    }

    private fun close() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        foreground = false
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        runCatching { unregisterReceiver(noisy) }
        wakeLock?.let { if (it.isHeld) it.release() }
        session.isActive = false
        session.release()
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "reading"
        private const val NOTIFICATION_ID = 7
        private const val ACTION_CLOSE = "close"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))
        }
    }
}
