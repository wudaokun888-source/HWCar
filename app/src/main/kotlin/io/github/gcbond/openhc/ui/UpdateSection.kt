package io.github.gcbond.openhc.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import io.github.gcbond.openhc.BuildConfig
import io.github.gcbond.openhc.R
import io.github.gcbond.openhc.security.Vault
import io.github.gcbond.openhc.update.UpdateChecker

/**
 * 「关于」里的检查更新：一行状态 + 一个按钮，发现新版本弹一个提示框，框里能直接下载并打开安装界面。
 *
 * 网络和写文件都放在后台线程（车机上别卡界面），进度用百分比回给主线程；下载走 [UpdateChecker]，
 * 直连 GitHub 连不上时自动换反代。装不装由车主在系统的安装界面里决定，应用只负责把包装好。
 */
@Composable
internal fun UpdateRow() {
    val context = LocalContext.current
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    val current = BuildConfig.VERSION_NAME

    SettingsGroup(stringResource(R.string.update_group)) {
        GroupRow(spacing = 8.dp) {
            RowHeader(
                stringResource(R.string.update_title),
                stringResource(R.string.update_hint),
                summary = stringResource(R.string.update_current, current),
            )
            ActionButton(
                text = stringResource(if (state is UpdateState.Checking) R.string.update_checking else R.string.update_check),
                enabled = state !is UpdateState.Checking && state !is UpdateState.Downloading,
                onClick = {
                    state = UpdateState.Checking
                    val app = context.applicationContext
                    val main = Handler(Looper.getMainLooper())
                    Thread({
                        val repo = UpdateChecker.Repo.parse(Vault.text(Vault.REPO))
                        val result = if (repo == null) {
                            UpdateChecker.Result.Failed(app.getString(R.string.update_no_repo))
                        } else {
                            UpdateChecker.check(repo, current)
                        }
                        main.post { state = result.toState(app) }
                    }, "HWCar-UpdateCheck").start()
                },
            )
            when (val s = state) {
                is UpdateState.Idle, is UpdateState.Checking -> Unit
                is UpdateState.UpToDate -> RowNote(stringResource(R.string.update_up_to_date), warn = false)
                is UpdateState.Failed -> RowNote(stringResource(R.string.update_failed, s.reason))
                is UpdateState.Available -> RowNote(stringResource(R.string.update_available, s.release.version), warn = false)
                is UpdateState.Downloading -> RowNote(stringResource(R.string.update_downloading, s.percent.coerceAtLeast(0)))
                is UpdateState.Downloaded -> RowNote(stringResource(R.string.update_downloaded), warn = false)
            }
        }
    }

    val s = state
    if (s is UpdateState.Available) {
        UpdateDialog(
            release = s.release,
            onDismiss = { state = UpdateState.Idle },
            onDownload = {
                state = UpdateState.Downloading(0)
                val app = context.applicationContext
                val main = Handler(Looper.getMainLooper())
                Thread({
                    val result = runCatching {
                        UpdateChecker.download(s.release, UpdateChecker.cacheDir(app)) { percent ->
                            main.post { state = UpdateState.Downloading(percent) }
                        }
                    }
                    main.post {
                        result.onSuccess { file ->
                            state = UpdateState.Downloaded
                            install(app, file)
                        }.onFailure {
                            state = UpdateState.Failed(app.getString(R.string.update_download_failed, it.message ?: ""))
                        }
                    }
                }, "HWCar-UpdateDownload").start()
            },
        )
    }
}

/** 检查更新这一步的状态。 */
private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Failed(val reason: String) : UpdateState
    data class Available(val release: UpdateChecker.Release) : UpdateState
    data class Downloading(val percent: Int) : UpdateState
    data object Downloaded : UpdateState
}

private fun UpdateChecker.Result.toState(context: Context): UpdateState = when (this) {
    is UpdateChecker.Result.UpToDate -> UpdateState.UpToDate
    is UpdateChecker.Result.Failed -> UpdateState.Failed(reason)
    is UpdateChecker.Result.Available -> UpdateState.Available(release)
}

/** 发现新版本时的提示框：版本号、大小、更新说明（最多几行，可滚动），下面「以后再说 / 下载并安装」。 */
@Composable
private fun UpdateDialog(release: UpdateChecker.Release, onDismiss: () -> Unit, onDownload: () -> Unit) {
    DialogCard(
        title = stringResource(R.string.update_dialog_title, release.version),
        onDismiss = onDismiss,
        dismissOnClickOutside = true,
        buttons = {
            ActionButton(stringResource(R.string.update_later), onDismiss)
            ActionButton(stringResource(R.string.update_download), onDownload, kind = ActionKind.PRIMARY)
        },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.update_size, sizeText(release.sizeBytes)),
                style = UiType.footnote,
                color = Palette.Muted,
            )
            Text(release.tag, style = UiType.footnote, color = Palette.Muted)
        }
        if (release.notes.isNotEmpty()) {
            Text(
                release.notes,
                style = UiType.body,
                color = Palette.Text2,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            stringResource(R.string.update_install_hint),
            style = UiType.footnote,
            color = Palette.Muted,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

private fun sizeText(bytes: Long): String = when {
    bytes <= 0 -> "—"
    bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    else -> String.format("%.0f KB", bytes / 1024.0)
}

/** 打开系统的安装界面。安卓 8 起还要车主先允许本应用「安装未知应用」，没允许时提示一句。 */
private fun install(context: Context, file: java.io.File) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        Toast.makeText(context, context.getString(R.string.update_need_install_permission), Toast.LENGTH_LONG).show()
        runCatching {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, context.getString(R.string.update_install_failed), Toast.LENGTH_LONG).show() }
}
