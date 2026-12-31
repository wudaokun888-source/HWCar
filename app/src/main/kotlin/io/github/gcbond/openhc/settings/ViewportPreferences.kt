package io.github.gcbond.openhc.settings

import android.content.Context
import androidx.core.content.edit

/** 画面比例。等比：画面完整、四周留黑边；铺满：没有黑边，但超出屏幕的部分被裁掉。 */
enum class VideoScale(val key: String) {
    FIT("fit"),
    FILL("fill");

    companion object {
        val DEFAULT = FIT

        fun parse(value: String?): VideoScale = entries.firstOrNull { it.key == value } ?: DEFAULT
    }
}

/**
 * 画面比例的存储（单独一个 SharedPreferences 文件）。任意线程可读写；改了下次投屏就生效
 * （投屏页每次进入时读一次，不需要重连）。
 */
class ViewportPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var scale: VideoScale
        get() = VideoScale.parse(prefs.getString(KEY_SCALE, null))
        set(value) = prefs.edit { putString(KEY_SCALE, value.key) }

    private companion object {
        const val FILE = "openhc-viewport"
        const val KEY_SCALE = "scale"
    }
}
