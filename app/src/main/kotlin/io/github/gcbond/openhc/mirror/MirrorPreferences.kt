package io.github.gcbond.openhc.mirror

import android.content.Context
import androidx.core.content.edit

/** 手机侧记住上次投给哪台车机（IP），下次直接点「开始投屏」。 */
internal object MirrorPreferences {
    private const val FILE = "openhc-mirror"
    private const val KEY_HOST = "host"

    fun host(context: Context): String =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_HOST, null).orEmpty()

    fun saveHost(context: Context, host: String) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(KEY_HOST, host) }
    }
}
