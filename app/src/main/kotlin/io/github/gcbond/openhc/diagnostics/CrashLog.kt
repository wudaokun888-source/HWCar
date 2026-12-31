package io.github.gcbond.openhc.diagnostics

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 崩溃记录：装在车机上的应用崩一次，日志就没了，用户只会说「刚才黑了一下」，事后查不出原因。
 *
 * 这里挂一个全局未捕获异常处理器：先把栈写进私有目录（`files/crash/`，只留最近 [KEEP] 次），
 * 再交回系统原来的处理器，不改变系统行为（该弹的崩溃框照弹）。
 *
 * 下次启动时读回来，在设置 → 关于 → 诊断里给一行「上次异常退出」，可以复制或清除；
 * 导出的诊断包里也带上这些文件（见 [DiagnosticsExport]）。
 */
object CrashLog {

    private const val DIR = "crash"
    private const val KEEP = 3
    private const val FILE_PREFIX = "crash-"
    private const val SUFFIX = ".txt"

    /** 装上全局处理器。应用启动时调一次；重复调用没有副作用。 */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is Handler) return
        Thread.setDefaultUncaughtExceptionHandler(Handler(app, previous))
    }

    /** 最近一次崩溃（按时间新的在前）；没有崩溃过返回空列表。 */
    fun recent(context: Context): List<Crash> =
        dir(context).listFiles { f -> f.isFile && f.name.startsWith(FILE_PREFIX) }
            ?.sortedByDescending { it.name }
            ?.mapNotNull { file ->
                runCatching {
                    val text = file.readText()
                    Crash(
                        time = text.lineSequence().firstOrNull()?.removePrefix(TIME_PREFIX).orEmpty(),
                        file = file,
                        text = text,
                    )
                }.getOrNull()
            }
            .orEmpty()

    /** 清掉所有崩溃记录。 */
    fun clear(context: Context) {
        dir(context).listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun dir(context: Context): File =
        File(context.filesDir, DIR).apply { if (!exists()) mkdirs() }

    private const val TIME_PREFIX = "时间："

    /** 一次崩溃记录。 */
    data class Crash(val time: String, val file: File, val text: String)

    private class Handler(private val app: Context, private val previous: Thread.UncaughtExceptionHandler?) :
        Thread.UncaughtExceptionHandler {

        override fun uncaughtException(thread: Thread, error: Throwable) {
            runCatching { write(thread, error) }
            // 交回系统（默认处理器会杀掉进程并记录 logcat）；没有的话手动结束，避免进程卡在坏状态里。
            if (previous != null) previous.uncaughtException(thread, error) else Runtime.getRuntime().exit(1)
        }

        private fun write(thread: Thread, error: Throwable) {
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date())
            val stack = StringWriter().also { writer -> PrintWriter(writer).use { error.printStackTrace(it) } }.toString()
            val text = buildString {
                append(TIME_PREFIX).append(stamp).append('\n')
                append("版本：").append(version()).append('\n')
                append("线程：").append(thread.name).append('\n')
                append("机型：").append(android.os.Build.MODEL).append(" · Android ").append(android.os.Build.VERSION.RELEASE)
                append('\n').append('\n')
                append(stack)
            }
            val dir = File(app.filesDir, DIR).apply { if (!exists()) mkdirs() }
            val name = FILE_PREFIX + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + SUFFIX
            File(dir, name).writeText(text)
            // 只留最近几次：一次崩一堆（连环崩）时不要把车机存储写满。
            dir.listFiles { f -> f.isFile && f.name.startsWith(FILE_PREFIX) }
                ?.sortedByDescending { it.name }
                ?.drop(KEEP)
                ?.forEach { runCatching { it.delete() } }
        }

        private fun version(): String = runCatching {
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            // longVersionCode 是安卓 9 才有的字段，车机里有安卓 7/8，按版本取。
            val code = if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            "${info.versionName}（$code）"
        }.getOrDefault("未知")
    }
}
