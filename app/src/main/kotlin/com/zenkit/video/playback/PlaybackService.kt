package com.zenkit.video.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.view.KeyEvent
import com.zenkit.video.MainActivity
import com.zenkit.video.R
import com.zenkit.video.VideoApplication
import com.zenkit.video.domain.VideoFormatter
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.playback.MediaButtonCommand
import com.zenkit.video.domain.playback.MediaButtonPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 后台播放前台服务：持有媒体会话（MediaSession）与 MediaStyle 通知，提供播放 / 暂停、上一首、下一首、关闭控制。
 * - 由 [ExoPlayerVideoPlayer] 在开始播放时启动、清空队列（停止 / 退出播放器）时停止；
 * - 通知与媒体会话都只读取应用级播放内核的快照，播放状态变化时同步刷新；
 * - 通知渠道为低优先级静音渠道，不发声、不震动；不申请 INTERNET，无额外数据上传。
 */
class PlaybackService : Service() {

    private val container by lazy { (application as VideoApplication).container }
    private val player: ExoPlayerVideoPlayer by lazy { container.player }
    private lateinit var notificationManager: NotificationManager
    private var session: MediaSession? = null
    private var inForeground = false

    /** 生命周期与前台服务一致：结束时取消在途的封面加载。 */
    private val coverScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var coverVideoId: Long = -1L
    private var coverBitmap: Bitmap? = null
    private var coverJob: Job? = null

    private val snapshotListener: (PlayerSnapshot) -> Unit = { snapshot ->
        onSnapshot(snapshot)
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
        session = MediaSession(this, SESSION_TAG).apply {
            setCallback(sessionCallback)
            setSessionActivity(contentIntent())
            isActive = true
        }
        player.addListener(snapshotListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 无论来自 startForegroundService 还是通知 / 画中画按钮，都先进入前台，避免 5 秒超时崩溃
        if (!ensureForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_TOGGLE -> {
                val snapshot = player.snapshot
                if (snapshot.isPlaying) player.pause() else player.togglePlayPause()
            }
            ACTION_PREVIOUS -> player.previous()
            ACTION_NEXT -> player.next()
            ACTION_CLOSE -> player.stop()
        }
        onSnapshot(player.snapshot)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        player.removeListener(snapshotListener)
        coverJob?.cancel()
        coverJob = null
        coverScope.cancel()
        coverBitmap = null
        coverVideoId = -1L
        session?.let {
            it.isActive = false
            it.release()
        }
        session = null
        inForeground = false
        notificationManager.cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------- 快照 → 通知 / 媒体会话 ----------

    private fun onSnapshot(snapshot: PlayerSnapshot) {
        val currentSession = session ?: return
        val video = snapshot.currentVideo
        if (video == null) {
            // 队列已清空（用户退出播放器或点击通知的关闭）：撤下通知并结束服务
            stopForeground(STOP_FOREGROUND_REMOVE)
            inForeground = false
            stopSelf()
            return
        }
        ensureCover(video)
        currentSession.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, video.displayTitle)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, snapshot.durationMs)
                .apply { currentCover(video.id)?.let { putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) } }
                .build(),
        )
        currentSession.setPlaybackState(buildPlaybackState(snapshot))
        val notification = buildNotification(snapshot) ?: return
        if (inForeground) {
            notificationManager.notify(NOTIFICATION_ID, notification)
        } else {
            startForegroundCompat(notification)
            inForeground = true
        }
    }

    /** 仅在封面属于当前视频时返回，避免切换视频后错用上一张封面。 */
    private fun currentCover(videoId: Long): Bitmap? =
        coverBitmap?.takeIf { coverVideoId == videoId && !it.isRecycled }

    /** 切换视频时先取内存缓存，未命中则异步解码缩略图，完成后刷新媒体会话与通知。 */
    private fun ensureCover(video: VideoItem) {
        if (coverVideoId == video.id) return
        coverJob?.cancel()
        coverJob = null
        coverVideoId = video.id
        coverBitmap = runCatching { container.thumbnailLoader.cached(video.id) }.getOrNull()
        if (coverBitmap != null) return
        coverJob = coverScope.launch {
            val bitmap = runCatching {
                container.thumbnailLoader.load(video.id, COVER_SIZE_PX, COVER_SIZE_PX)
            }.getOrNull() ?: return@launch
            if (coverVideoId != video.id) return@launch
            coverBitmap = bitmap
            onSnapshot(player.snapshot)
        }
    }

    private fun ensureForeground(): Boolean {
        val snapshot = player.snapshot
        if (!snapshot.hasQueue) return false
        val notification = buildNotification(snapshot) ?: return false
        if (!inForeground) {
            startForegroundCompat(notification)
            inForeground = true
        } else {
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
        return true
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildPlaybackState(snapshot: PlayerSnapshot): PlaybackState {
        val position = if (snapshot.phase == PlaybackPhase.ENDED) {
            snapshot.durationMs
        } else {
            player.currentPositionMs()
        }
        val state = when {
            snapshot.error != null -> PlaybackState.STATE_ERROR
            snapshot.phase == PlaybackPhase.ENDED -> PlaybackState.STATE_PAUSED
            snapshot.isPlaying -> PlaybackState.STATE_PLAYING
            snapshot.phase == PlaybackPhase.BUFFERING -> PlaybackState.STATE_BUFFERING
            else -> PlaybackState.STATE_PAUSED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_STOP
        return PlaybackState.Builder()
            .setActions(actions)
            .setState(state, position.coerceAtLeast(0L), if (snapshot.isPlaying) snapshot.speed else 0f)
            .build()
    }

    private fun buildNotification(snapshot: PlayerSnapshot): Notification? {
        val video = snapshot.currentVideo ?: return null
        val token = session?.sessionToken ?: return null
        val playing = snapshot.isPlaying || snapshot.phase == PlaybackPhase.BUFFERING
        val positionLabel = "${snapshot.index + 1} / ${snapshot.queue.size} · ${VideoFormatter.formatDuration(snapshot.durationMs)}"
        val toggleIcon = if (playing) R.drawable.ic_stat_pause else R.drawable.ic_stat_play
        val toggleTitle = if (playing) R.string.action_pause else R.string.action_play
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_video)
            .setContentTitle(video.displayTitle)
            .setContentText(positionLabel)
            .setContentIntent(contentIntent())
            .setDeleteIntent(servicePendingIntent(ACTION_CLOSE, REQUEST_CLOSE))
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .apply { currentCover(video.id)?.let { setLargeIcon(it) } }
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(snapshot.isPlaying)
            .addAction(serviceAction(R.drawable.ic_stat_previous, R.string.action_previous, ACTION_PREVIOUS, REQUEST_PREVIOUS))
            .addAction(serviceAction(toggleIcon, toggleTitle, ACTION_TOGGLE, REQUEST_TOGGLE))
            .addAction(serviceAction(R.drawable.ic_stat_next, R.string.action_next, ACTION_NEXT, REQUEST_NEXT))
            .addAction(serviceAction(R.drawable.ic_stat_close, R.string.action_close, ACTION_CLOSE, REQUEST_CLOSE))
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(token)
                    .setShowActionsInCompactView(0, 1, 2),
            )
        return builder.build()
    }

    private fun serviceAction(iconRes: Int, titleRes: Int, action: String, requestCode: Int): Notification.Action =
        Notification.Action.Builder(
            Icon.createWithResource(this, iconRes),
            getString(titleRes),
            servicePendingIntent(action, requestCode),
        ).build()

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, PlaybackService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun contentIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel() {
        if (notificationManager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        notificationManager.createNotificationChannel(channel)
    }

    private val sessionCallback = object : MediaSession.Callback() {
        override fun onPlay() {
            player.play()
        }

        override fun onPause() {
            player.pause()
        }

        override fun onSkipToNext() {
            player.next()
        }

        override fun onSkipToPrevious() {
            player.previous()
        }

        override fun onSeekTo(pos: Long) {
            player.seekTo(pos)
        }

        override fun onStop() {
            player.stop()
        }

        /**
         * 有线耳机 / 蓝牙 / 车载等媒体按键：自己按 [MediaButtonPolicy] 映射，保证线控单击就是播放 / 暂停切换，
         * 并吞掉抬起与长按重复事件，避免平台默认行为再触发一次；不认识的键码交回平台。
         */
        @Suppress("DEPRECATION")
        override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
            val event = mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT) as? KeyEvent
                ?: return super.onMediaButtonEvent(mediaButtonIntent)
            if (!MediaButtonPolicy.handlesKey(event.keyCode)) return super.onMediaButtonEvent(mediaButtonIntent)
            val command = MediaButtonPolicy.commandFor(event.keyCode, event.action, event.repeatCount) ?: return true
            when (command) {
                MediaButtonCommand.PLAY -> player.play()
                MediaButtonCommand.PAUSE -> player.pause()
                MediaButtonCommand.TOGGLE -> player.togglePlayPause()
                MediaButtonCommand.NEXT -> player.next()
                MediaButtonCommand.PREVIOUS -> player.previous()
                MediaButtonCommand.STOP -> player.stop()
            }
            return true
        }
    }

    companion object {
        const val CHANNEL_ID = "playback"
        const val NOTIFICATION_ID = 1001
        private const val SESSION_TAG = "ZenKitVideo"

        const val ACTION_TOGGLE = "com.zenkit.video.action.TOGGLE"
        const val ACTION_PREVIOUS = "com.zenkit.video.action.PREVIOUS"
        const val ACTION_NEXT = "com.zenkit.video.action.NEXT"
        const val ACTION_CLOSE = "com.zenkit.video.action.CLOSE"

        /** 通知大图标 / 媒体封面的缩略图边长（px）。 */
        private const val COVER_SIZE_PX = 512

        private const val REQUEST_OPEN = 1
        private const val REQUEST_PREVIOUS = 2
        private const val REQUEST_TOGGLE = 3
        private const val REQUEST_NEXT = 4
        private const val REQUEST_CLOSE = 5

        fun start(context: Context) {
            val intent = Intent(context, PlaybackService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PlaybackService::class.java))
        }
    }
}
