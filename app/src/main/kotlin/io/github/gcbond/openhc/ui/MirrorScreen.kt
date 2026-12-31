package io.github.gcbond.openhc.ui

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.gcbond.openhc.R
import io.github.gcbond.openhc.mirror.MirrorAddress
import io.github.gcbond.openhc.mirror.MirrorPreferences
import io.github.gcbond.openhc.mirror.MirrorProtocol
import io.github.gcbond.openhc.mirror.MirrorSender
import io.github.gcbond.openhc.mirror.MirrorServer
import io.github.gcbond.openhc.mirror.MirrorService
import io.github.gcbond.openhc.mirror.MirrorSession
import io.github.gcbond.openhc.platform.media.VideoDecoder
import io.github.gcbond.openhc.projection.ProjectionSurface
import io.github.gcbond.openhc.settings.VideoScale
import io.github.gcbond.openhc.settings.ViewportPreferences

/**
 * 「手机投屏」页：同一个安装包，两边各用一半。
 *
 * 车机（接收）：开一条本地连接，把手机的 H.264 码流交给现有解码器铺满屏幕；
 * 手机（发送）：抓屏 + 硬编 + TCP 发出去，抓屏挂在前台服务上，退到后台也继续。
 *
 * 先把角色选清楚再动，避免车机上误点「开始投屏」把录屏权限弹出来。
 */
@Composable
internal fun MirrorScreen(onBack: () -> Unit) {
    var role by rememberSaveable { mutableStateOf<MirrorRole?>(null) }
    val context = LocalContext.current
    val fill = remember(context) { ViewportPreferences(context).scale == VideoScale.FILL }
    Column(Modifier.fillMaxSize().background(Palette.Background)) {
        TopBar(
            start = {
                TopBarButton(stringResource(R.string.action_back), onBack)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.mirror_title), style = UiType.title(LocalCompact.current), color = Palette.Text)
            },
            end = {},
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        when (role) {
            null -> MirrorRolePicker(onPick = { role = it }, onBack = onBack)
            MirrorRole.CAR -> CarPanel(fill = fill, onSwitchRole = { role = null })
            MirrorRole.PHONE -> PhonePanel(onSwitchRole = { role = null })
        }
    }
}

internal enum class MirrorRole { CAR, PHONE }

/** 选角色：两张大卡片，说明写在卡片里，点整张卡就是选它。 */
@Composable
private fun MirrorRolePicker(onPick: (MirrorRole) -> Unit, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.PageSide, vertical = Dimens.Space4),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space4),
    ) {
        Text(stringResource(R.string.mirror_intro), style = UiType.body, color = Palette.Text2)
        RoleCard(stringResource(R.string.mirror_role_car), stringResource(R.string.mirror_role_car_desc)) { onPick(MirrorRole.CAR) }
        RoleCard(stringResource(R.string.mirror_role_phone), stringResource(R.string.mirror_role_phone_desc)) { onPick(MirrorRole.PHONE) }
    }
}

@Composable
private fun RoleCard(title: String, description: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CardRadius))
            .background(Palette.Card)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = Palette.Accent),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(Dimens.Space4),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Space3)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = UiType.rowTitle(LocalCompact.current), color = Palette.Text)
                Text(description, style = UiType.rowDesc(LocalCompact.current), color = Palette.Muted)
            }
            Icon(Glyphs.Chevron, contentDescription = null, tint = Palette.Muted, modifier = Modifier.size(14.dp))
        }
    }
}

/** 车机侧：开接收口、显示地址；连上以后整块屏都是手机画面。 */
@Composable
private fun CarPanel(fill: Boolean, onSwitchRole: () -> Unit) {
    var state by remember { mutableStateOf<MirrorServer.State>(MirrorServer.State.Stopped) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    val main = remember { Handler(Looper.getMainLooper()) }
    val decoder = remember {
        VideoDecoder(object : VideoDecoder.Listener {
            override fun onVideoSizeChanged(width: Int, height: Int) {
                main.post {
                    videoWidth = width
                    videoHeight = height
                }
            }
        })
    }
    val server = remember {
        MirrorServer(
            onState = { state = it },
            onHeader = { header ->
                decoder.prepare(header.width, header.height, header.fps)
                main.post {
                    videoWidth = header.width
                    videoHeight = header.height
                }
            },
            onFrame = { frame -> decoder.queueAccessUnit(frame, 0, frame.size) },
        )
    }
    DisposableEffect(Unit) {
        onDispose {
            server.stop()
            decoder.close()
        }
    }
    val connected = state is MirrorServer.State.Connected

    if (connected) {
        // 连上就把整页交给画面，只留左上角一枚半透明小药丸提示怎么退出（HIG：全屏内容是主角，控件让位）。
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ProjectionSurface(
                decoder = decoder,
                videoWidth = videoWidth,
                videoHeight = videoHeight,
                onInput = {},
                modifier = Modifier.fillMaxSize(),
                fullScreen = false,
                fillScreen = fill,
            )
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .background(Color(0x99000000), androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton(stringResource(R.string.action_back), { server.stop() }, primary = false)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.mirror_car_connected), style = UiType.footnote, color = Color.White)
            }
        }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.PageSide, vertical = Dimens.Space4),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space4),
    ) {
        val address = remember(state) { MirrorAddress.primary() }
        CardBox {
            Column(Modifier.padding(Dimens.Space4), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.mirror_car_address), style = UiType.groupTitle(LocalCompact.current), color = Palette.Muted)
                Text(
                    address?.let { "$it:${MirrorProtocol.PORT}" } ?: stringResource(R.string.mirror_car_no_address),
                    style = UiType.title(LocalCompact.current),
                    color = if (address != null) Palette.Text else Palette.Danger,
                )
                Text(
                    stringResource(R.string.mirror_car_port, MirrorProtocol.PORT),
                    style = UiType.footnote,
                    color = Palette.Muted,
                )
                when (val s = state) {
                    is MirrorServer.State.Listening -> Text(stringResource(R.string.mirror_car_waiting), style = UiType.rowDesc(LocalCompact.current), color = Palette.Accent)
                    is MirrorServer.State.Failed -> RowNote(stringResource(R.string.mirror_car_failed, s.reason))
                    else -> Unit
                }
            }
        }
        ActionButton(
            text = stringResource(
                if (state is MirrorServer.State.Listening) R.string.mirror_car_stop else R.string.mirror_car_start,
            ),
            kind = ActionKind.PRIMARY,
            onClick = {
                if (state is MirrorServer.State.Listening) server.stop() else server.start()
            },
        )
        ActionButton(stringResource(R.string.mirror_back_to_role), onClick = onSwitchRole)
        SectionFooter(stringResource(R.string.mirror_car_hint))
    }
}

/** 手机侧：填车机地址、要一次录屏权限、交给前台服务往前发。 */
@Composable
private fun PhonePanel(onSwitchRole: () -> Unit) {
    val context = LocalContext.current
    var host by rememberSaveable { mutableStateOf(MirrorPreferences.host(context)) }
    val session by MirrorSession.state.collectAsState()
    var permissionAsked by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val metrics = context.resources.displayMetrics
            val (width, height) = encodeSize(metrics.widthPixels, metrics.heightPixels)
            MirrorPreferences.saveHost(context, host.trim())
            MirrorService.start(
                context = context,
                host = host.trim(),
                width = width,
                height = height,
                density = metrics.densityDpi,
                fps = ENCODE_FPS,
                resultCode = result.resultCode,
                data = data,
            )
        }
    }
    // 安卓 13 起要用户允许通知，否则前台服务的通知不显示（投屏本身照常）。
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissionAsked = true }

    val streaming = session is MirrorSender.State.Streaming || session is MirrorSender.State.Connecting

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.PageSide, vertical = Dimens.Space4),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space4),
    ) {
        CardBox {
            Column(Modifier.padding(Dimens.Space4), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.mirror_phone_host), style = UiType.groupTitle(LocalCompact.current), color = Palette.Muted)
                HostField(host, enabled = !streaming) { host = it }
                Text(stringResource(R.string.mirror_phone_host_hint), style = UiType.footnote, color = Palette.Muted)
            }
        }
        when (val s = session) {
            is MirrorSender.State.Connecting -> RowNote(stringResource(R.string.mirror_phone_connecting), warn = false)
            is MirrorSender.State.Streaming -> RowNote(stringResource(R.string.mirror_phone_streaming, s.width, s.height), warn = false)
            is MirrorSender.State.Failed -> RowNote(stringResource(R.string.mirror_phone_failed, s.reason))
            is MirrorSender.State.Stopped -> RowNote(stringResource(R.string.mirror_phone_stopped), warn = false)
            null -> Unit
        }
        ActionButton(
            text = stringResource(if (streaming) R.string.mirror_phone_stop else R.string.mirror_phone_start),
            kind = if (streaming) ActionKind.DANGER else ActionKind.PRIMARY,
            enabled = streaming || host.isNotBlank(),
            onClick = {
                if (streaming) {
                    MirrorService.stop(context)
                    MirrorSession.clear()
                } else {
                    requestNotifications(context, notificationLauncher, permissionAsked)
                    val manager = context.getSystemService(MediaProjectionManager::class.java)
                    launcher.launch(manager.createScreenCaptureIntent())
                }
            },
        )
        ActionButton(stringResource(R.string.mirror_back_to_role), onClick = onSwitchRole)
        SectionFooter(stringResource(R.string.mirror_phone_hint))
    }
}

/** 地址输入框：等宽数字、只允许主机名/端口字符，样式跟设置页的输入框一致。 */
@Composable
private fun HostField(value: String, enabled: Boolean, onChange: (String) -> Unit) {
    val compact = LocalCompact.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (compact) 44.dp else 48.dp)
            .background(Palette.Button, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                stringResource(R.string.mirror_phone_host_hint),
                style = UiType.rowTitle(compact),
                color = Palette.Muted,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = { text -> onChange(text.filter { it.isDigit() || it == '.' || it == ':' }) },
            enabled = enabled,
            singleLine = true,
            textStyle = UiType.rowTitle(compact).copy(color = Palette.Text),
            cursorBrush = SolidColor(Palette.Accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 送出去的画面尺寸：长边压到 [MAX_LONG_SIDE] 以内、取偶数（编码器要求）。 */
private fun encodeSize(width: Int, height: Int): Pair<Int, Int> {
    val long = maxOf(width, height).coerceAtLeast(2)
    val scale = if (long > MAX_LONG_SIDE) MAX_LONG_SIDE.toFloat() / long else 1f
    val w = ((width * scale).toInt() / 2 * 2).coerceAtLeast(2)
    val h = ((height * scale).toInt() / 2 * 2).coerceAtLeast(2)
    return w to h
}

private fun requestNotifications(
    context: Context,
    launcher: androidx.activity.result.ActivityResultLauncher<String>,
    alreadyAsked: Boolean,
) {
    if (alreadyAsked || android.os.Build.VERSION.SDK_INT < 33) return
    if (context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) return
    launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
}

private const val MAX_LONG_SIDE = 1440
private const val ENCODE_FPS = 30
