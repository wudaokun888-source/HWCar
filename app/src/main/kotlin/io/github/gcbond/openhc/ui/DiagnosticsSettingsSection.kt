package io.github.gcbond.openhc.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale
import io.github.gcbond.openhc.R
import io.github.gcbond.openhc.diagnostics.CrashLog
import io.github.gcbond.openhc.diagnostics.LiveStats
import io.github.gcbond.openhc.diagnostics.DiagnosticsExport

/**
 * 设置页「诊断」一组：导出诊断日志（[DiagnosticsExport]）。导出要读写几 MB 文件，放在后台线程上做，
 * 完成后在行下面显示存到了哪里（或者为什么没存成）。
 */
@Composable
internal fun DiagnosticsSettingsSection() {
    val context = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    SettingsGroup(stringResource(R.string.settings_group_diagnostics)) {
        GroupRow(spacing = 8.dp) {
            RowHeader(
                stringResource(R.string.settings_diag_export),
                stringResource(R.string.settings_diag_export_hint),
                summary = stringResource(R.string.settings_diag_export_summary),
            )
            ActionButton(
                text = stringResource(if (busy) R.string.settings_diag_exporting else R.string.settings_diag_export_button),
                enabled = !busy,
                onClick = {
                    busy = true
                    note = null
                    val app = context.applicationContext
                    val main = Handler(Looper.getMainLooper())
                    Thread({
                        val result = DiagnosticsExport.export(app)
                        main.post {
                            busy = false
                            note = when (result) {
                                is DiagnosticsExport.Result.Saved -> app.getString(R.string.settings_diag_saved, result.location) to false
                                is DiagnosticsExport.Result.Failed -> app.getString(R.string.settings_diag_failed, result.reason) to true
                            }
                        }
                    }, "OpenHC-DiagExport").start()
                },
            )
            note?.let { (text, warn) -> RowNote(text, warn) }
        }
        CrashRow()
        LiveStatsRow()
    }
}

/**
 * 「实时指标」：解码器每秒回调一次的 [io.github.gcbond.openhc.platform.media.VideoStats]（经 [LiveStats] 留存）。
 * 只在页面开着时每秒取一次，离开就停；没有在投屏时只说一句「没有在投屏」，不给一排空值。
 */
@Composable
private fun LiveStatsRow() {
    var stats by remember { mutableStateOf(LiveStats.latest()) }
    LaunchedEffect(Unit) {
        while (true) {
            stats = LiveStats.latest()
            delay(1_000)
        }
    }
    val dash = stringResource(R.string.diag_live_unknown)
    GroupRow(spacing = 6.dp) {
        val current = stats
        RowHeader(
            stringResource(R.string.diag_live_title),
            stringResource(R.string.diag_live_hint),
            summary = if (current == null) {
                stringResource(R.string.diag_live_none)
            } else {
                stringResource(
                    R.string.diag_live_summary,
                    if (current.width > 0) "${current.width}×${current.height}" else dash,
                    fps(current.renderedFps, dash),
                )
            },
        )
        if (current != null) {
            RowDescription(
                stringResource(
                    R.string.diag_live_fps,
                    fps(current.inputFps, dash),
                    fps(current.decodedFps, dash),
                    fps(current.renderedFps, dash),
                ),
            )
            RowDescription(stringResource(R.string.diag_live_drop, current.dropped, current.totalDropped))
            RowDescription(
                stringResource(
                    R.string.diag_live_latency,
                    ms(current.avgDecodeLatencyMs, dash),
                    ms(current.maxDecodeLatencyMs, dash),
                    current.codecName ?: dash,
                ),
            )
            if (current.waitingForKeyFrame) RowNote(stringResource(R.string.diag_live_wait_key))
        }
    }
}

/** 每秒帧数：一位小数；-1 表示系统没回报。 */
private fun fps(value: Float, dash: String): String =
    if (value < 0f) dash else String.format(Locale.CHINA, "%.1f", value)

private fun ms(value: Float, dash: String): String =
    if (value < 0f) dash else String.format(Locale.CHINA, "%.1f", value)

/**
 * 「上次异常退出」：崩溃时由 [CrashLog] 记下的栈，在这里给车主看一眼。
 * 没有记录时只说一句「没有」；有记录时按时间新的在前，能查看、复制（发给开发者）、清除。
 */
@Composable
private fun CrashRow() {
    val context = LocalContext.current
    var crashes by remember { mutableStateOf(CrashLog.recent(context)) }
    var viewing by remember { mutableStateOf<CrashLog.Crash?>(null) }

    GroupRow(spacing = 8.dp) {
        val latest = crashes.firstOrNull()
        RowHeader(
            stringResource(R.string.diag_crash_title),
            stringResource(R.string.diag_crash_hint),
            summary = when {
                latest == null -> stringResource(R.string.diag_crash_none)
                crashes.size == 1 -> stringResource(R.string.diag_crash_latest, latest.time)
                else -> stringResource(R.string.diag_crash_summary, latest.time, crashes.size)
            },
        )
        if (latest != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(stringResource(R.string.diag_crash_detail), onClick = { viewing = latest })
                ActionButton(stringResource(R.string.diag_crash_copy), onClick = {
                    copy(context, latest.text)
                    Toast.makeText(context, context.getString(R.string.diag_crash_copied), Toast.LENGTH_SHORT).show()
                })
                ActionButton(stringResource(R.string.diag_crash_clear), kind = ActionKind.DANGER, onClick = {
                    CrashLog.clear(context)
                    crashes = CrashLog.recent(context)
                })
            }
        }
    }

    viewing?.let { crash ->
        DialogCard(
            title = stringResource(R.string.diag_crash_title),
            onDismiss = { viewing = null },
            dismissOnClickOutside = true,
            buttons = {
                ActionButton(stringResource(R.string.diag_crash_copy), onClick = { copy(context, crash.text) })
                ActionButton(stringResource(R.string.diag_crash_close), { viewing = null }, kind = ActionKind.PRIMARY)
            },
        ) {
            Text(
                crash.text,
                style = UiType.footnote,
                color = Palette.Text2,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            )
        }
    }
}

private fun copy(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("HWCar crash", text))
}
