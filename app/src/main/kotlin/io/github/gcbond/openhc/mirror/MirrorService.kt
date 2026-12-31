package io.github.gcbond.openhc.mirror

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import io.github.gcbond.openhc.MainActivity
import io.github.gcbond.openhc.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.concurrent.thread

/**
 * 手机侧的投屏服务：抓屏必须挂在前台服务上（安卓 14 起还必须是 mediaProjection 类型的前台服务），
 * 界面退到后台、锁屏也不断流。
 *
 * 安卓 14 的顺序要求是死的：先 startForeground（带类型），再 getMediaProjection，再注册回调，
 * 最后才能 createVirtualDisplay。顺序反了系统直接抛异常，所以这里严格照这个顺序写。
 */
class MirrorService : Service() {

    private var sender: MirrorSender? = null
    private var projection: MediaProjection? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> start(intent)
        }
        return START_NOT_STICKY
    }

    private fun start(intent: Intent) {
        val host = intent.getStringExtra(EXTRA_HOST).orEmpty()
        val width = intent.getIntExtra(EXTRA_WIDTH, 0)
        val height = intent.getIntExtra(EXTRA_HEIGHT, 0)
        val density = intent.getIntExtra(EXTRA_DENSITY, 0)
        val fps = intent.getIntExtra(EXTRA_FPS, 30)
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (host.isBlank() || width <= 0 || height <= 0 || resultData == null) {
            MirrorSession.publish(MirrorSender.State.Failed("投屏参数不完整"))
            stopSelf()
            return
        }

        // 1) 先起前台（安卓 14 必须在取 MediaProjection 之前）。
        startForeground(NOTIFICATION_ID, notification())
        // 2) 取 MediaProjection。
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mediaProjection = runCatching { manager.getMediaProjection(resultCode, resultData) }.getOrNull()
        if (mediaProjection == null) {
            MirrorSession.publish(MirrorSender.State.Failed("没有拿到录屏授权"))
            stopSelf()
            return
        }
        projection = mediaProjection
        // 3) 注册回调：安卓 14 要求 createVirtualDisplay 之前必须注册，用户点系统通知里的「停止」也从这里回来。
        mediaProjection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopSelf()
            }
        }, null)

        val created = MirrorSender(mediaProjection, host) { state ->
            MirrorSession.publish(state)
            if (state is MirrorSender.State.Failed || state is MirrorSender.State.Stopped) stopSelf()
        }
        sender = created
        thread(name = "HWCar-MirrorSender", isDaemon = true) {
            created.start(width, height, density, fps)
        }
    }

    override fun onDestroy() {
        sender?.stop()
        sender = null
        projection = null
        if (MirrorSession.state.value !is MirrorSender.State.Failed) {
            MirrorSession.publish(MirrorSender.State.Stopped)
        }
        super.onDestroy()
    }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, MirrorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mirror)
            .setContentTitle(getString(R.string.mirror_notification_title))
            .setContentText(getString(R.string.mirror_notification_text))
            .setContentIntent(open)
            .addAction(0, getString(R.string.mirror_notification_stop), stop)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL,
            getString(R.string.mirror_notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        ).apply { setShowBadge(false) }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL = "hwcar-mirror"
        private const val NOTIFICATION_ID = 0x4D52
        private const val ACTION_START = "io.github.gcbond.openhc.mirror.START"
        private const val ACTION_STOP = "io.github.gcbond.openhc.mirror.STOP"
        private const val EXTRA_HOST = "host"
        private const val EXTRA_WIDTH = "width"
        private const val EXTRA_HEIGHT = "height"
        private const val EXTRA_DENSITY = "density"
        private const val EXTRA_FPS = "fps"
        private const val EXTRA_RESULT_CODE = "resultCode"
        private const val EXTRA_RESULT_DATA = "resultData"

        /** 起投屏。授权 Intent 由界面的 MediaProjection 弹窗给。 */
        fun start(context: Context, host: String, width: Int, height: Int, density: Int, fps: Int, resultCode: Int, data: Intent) {
            val intent = Intent(context, MirrorService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_HOST, host)
                .putExtra(EXTRA_WIDTH, width)
                .putExtra(EXTRA_HEIGHT, height)
                .putExtra(EXTRA_DENSITY, density)
                .putExtra(EXTRA_FPS, fps)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, data)
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, MirrorService::class.java).setAction(ACTION_STOP))
        }
    }
}

/** 手机侧投屏状态，界面订阅它；服务与界面在同一个进程里，直接共享。 */
object MirrorSession {
    private val mutable = MutableStateFlow<MirrorSender.State?>(null)
    val state: StateFlow<MirrorSender.State?> = mutable

    internal fun publish(value: MirrorSender.State) {
        mutable.value = value
    }

    fun clear() {
        mutable.value = null
    }
}
