package io.github.gcbond.openhc.diagnostics

import android.os.SystemClock
import io.github.gcbond.openhc.platform.media.VideoStats

/**
 * 最新的解码统计：解码器每秒回调一次 [VideoStats]，这里只留最后一份，给「设置 → 诊断 → 实时指标」看。
 *
 * 投屏卡顿、花屏、黑屏时，车主不用抓日志就能报出「上屏只有 12 帧、平均解码 8ms」这种有用的话。
 * 只是内存里的一份快照，不落盘；停投很久之后 [latest] 会返回 null，界面据此说「没有在投屏」。
 */
object LiveStats {

    /** 超过这么久没新的统计，就当没在投屏（统计窗口本来就是 1 秒左右）。 */
    private const val STALE_MS = 3_000L

    @Volatile
    private var snapshot: VideoStats? = null

    @Volatile
    private var atMs = 0L

    /** 解码线程调用，别做重活。 */
    fun publish(stats: VideoStats) {
        snapshot = stats
        atMs = SystemClock.elapsedRealtime()
    }

    /** 最近一份统计；太旧或从没有过返回 null。 */
    fun latest(): VideoStats? {
        val current = snapshot ?: return null
        return if (SystemClock.elapsedRealtime() - atMs <= STALE_MS) current else null
    }
}
