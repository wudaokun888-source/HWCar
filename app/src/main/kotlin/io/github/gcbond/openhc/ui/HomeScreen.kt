package io.github.gcbond.openhc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.gcbond.openhc.BuildConfig
import io.github.gcbond.openhc.IdentityLoader
import io.github.gcbond.openhc.R
import io.github.gcbond.openhc.connection.ConnectionUiState
import io.github.gcbond.openhc.connection.Notice
import io.github.gcbond.openhc.connection.Phase
import io.github.gcbond.openhc.connection.Step
import io.github.gcbond.openhc.settings.AppSettings
import io.github.gcbond.openhc.settings.CarProfile
import io.github.gcbond.openhc.settings.CarProfiles
import io.github.gcbond.openhc.settings.WirelessPreferences
import io.github.gcbond.openhc.wireless.AutoHold
import io.github.gcbond.openhc.wireless.WirelessNotice
import io.github.gcbond.openhc.wireless.WirelessPhase
import io.github.gcbond.openhc.wireless.WirelessUiState

/** 首页上和有线连接有关的操作。 */
internal class HomeActions(
    val onStart: () -> Unit,
    val onStop: () -> Unit,
    val onRetryNow: () -> Unit,
    val onGrantVpn: () -> Unit,
    val onResetTrustStore: () -> Unit,
    /** 车机上插着华为 / 荣耀手机。 */
    val phonePlugged: () -> Boolean,
)

/** 内容宽到这个值，等扫码时二维码和说明左右排、空闲时两种连法并排。 */
private val WIDE_CARD_MIN = 640.dp

/**
 * 首页：顶栏左边应用名、正中深浅色切换、右边「设置」；下面一张「连接手机」卡片，页脚是当前模式和版本。
 * 缺身份参数、或车机 WiFi 要车主自己打开时，卡片上面一条提示。
 *
 * 卡片不分有线、无线：空闲时写两种连法（点「开始连接」扫码、插数据线），按钮是「开始连接」（走无线扫码）；
 * 插线由 MainActivity 直接开始有线（插线优先）。开着「只用数据线连接」时不扫码、没有按钮，插上就连。
 * 有线在进行时卡片显示有线的状态，无线在进行时显示无线的（等扫码时是二维码）。窄屏整页滚动。
 */
@Composable
internal fun HomeScreen(
    wired: ConnectionUiState,
    wireless: WirelessUiState,
    identity: IdentityLoader.Result,
    actions: HomeActions,
    wirelessActions: WirelessActions,
    onShowProjection: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { WirelessPreferences(context) }
    val appSettings = remember(context) { AppSettings(context) }
    val carProfile = CarProfiles.byId(appSettings.carProfileId)
    val identityLoaded = identity is IdentityLoader.Result.Loaded
    // 设置是在设置页里改的，回到首页时首页重新组合，这里每次读到的都是新值。
    val wiredOnly = prefs.wiredOnly
    var supportOpen by rememberSaveable { mutableStateOf(false) }
    if (supportOpen) RewardDialog(onDismiss = { supportOpen = false })
    val wiredState = wired.withoutIdentityNotice()
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .systemBarsPadding(),
    ) {
        val compact = maxHeight < Dimens.CompactHeight
        val side = when {
            maxWidth >= 1000.dp -> 48.dp
            maxWidth >= Dimens.WIDE_PAGE_MIN -> Dimens.PageSide
            else -> Dimens.PageSideNarrow
        }
        val wide = maxWidth - side * 2 >= WIDE_CARD_MIN
        // 够高才让卡片撑满一屏（二维码按剩下的空间取大小）；竖屏小屏整页滚动。
        val fill = wide || maxHeight >= maxWidth
        val gap = if (compact) 12.dp else 20.dp
        CompositionLocalProvider(LocalCompact provides compact) {
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (fill) Modifier else Modifier.verticalScroll(rememberScrollState()))
                    .padding(horizontal = side),
            ) {
                HomeTopBar(onOpenSettings, Modifier.padding(top = if (compact) 10.dp else 18.dp))
                IdentityHomeNotice(identity, Modifier.padding(top = gap))
                WifiRestoreCard(Modifier.padding(top = gap))
                HomeBanners(wiredState, wireless, wiredOnly, wirelessActions, Modifier.padding(top = gap))
                ConnectCard(
                    wiredState,
                    wireless,
                    identityLoaded,
                    wiredOnly,
                    actions,
                    wirelessActions,
                    onShowProjection,
                    carProfile = carProfile,
                    fillHeight = fill,
                    wide = wide,
                    onOpenReward = { supportOpen = true },
                    modifier = (if (fill) Modifier.weight(1f) else Modifier)
                        .fillMaxWidth()
                        .padding(top = gap, bottom = if (compact) 8.dp else 12.dp),
                )
                HomeFooter(prefs)
            }
        }
    }
}

/** 顶栏：左边「设置」（窄屏只留齿轮），正中深浅色切换，右边应用标记和名称。 */
@Composable
private fun HomeTopBar(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val narrow = maxWidth < 520.dp
        TopBar(
            start = {
                if (narrow) {
                    TopBarIconButton(Glyphs.Gear, stringResource(R.string.action_settings), onOpenSettings)
                } else {
                    TopBarButton(stringResource(R.string.action_settings), onOpenSettings, glyph = Glyphs.Gear)
                }
            },
            end = {
                if (!narrow) AppMark()
                Text(
                    stringResource(R.string.app_name),
                    style = UiType.title(LocalCompact.current).copy(fontSize = if (narrow) 22.sp else 28.sp),
                    color = Palette.Text,
                    maxLines = 1,
                )
            },
        )
    }
}

/**
 * 首页的卡片：有线在进行就显示有线的状态，无线在进行就显示无线的（等扫码时是二维码），都没有就是两种连法和「开始连接」。
 * 除了等扫码，都是居中排：大图标、状态、一两句说明、按钮；内容少时在卡片里上下居中，多了能滚动。
 */
@Composable
private fun ConnectCard(
    wired: ConnectionUiState,
    wireless: WirelessUiState,
    identityLoaded: Boolean,
    wiredOnly: Boolean,
    actions: HomeActions,
    wirelessActions: WirelessActions,
    onShowProjection: () -> Unit,
    carProfile: CarProfile,
    fillHeight: Boolean,
    wide: Boolean,
    onOpenReward: () -> Unit,
    modifier: Modifier,
) {
    CardBox(modifier) {
        when {
            wired.phase != Phase.IDLE -> {
                // 要用户动手处理的状态（关 USB 调试、拔线重插、手机迟迟不响应）用提醒色。
                val warning = wired.phase == Phase.USB_DEBUGGING_ON || wired.phase == Phase.REPLUG_REQUIRED ||
                    wired.step == Step.PHONE_SWITCH_SLOW
                Hero(
                    fillHeight,
                    top = { StatusHead(Glyphs.Plug, phaseTitle(wired.phase), if (warning) Palette.Warn else Palette.Text) },
                    body = { WiredBody(wired, warning) },
                    buttons = { WiredButtons(wired, actions, onShowProjection) },
                )
            }
            wireless.phase != WirelessPhase.IDLE -> {
                val qr = wireless.qrCode.takeIf { wireless.phase == WirelessPhase.WAITING_FOR_SCAN }
                if (qr != null) {
                    WirelessScanContent(wireless, qr, wirelessActions, fillHeight, wide)
                } else {
                    Hero(
                        fillHeight,
                        top = { StatusHead(Glyphs.Wifi, wirelessPhaseTitle(wireless), Palette.Text) },
                        body = { WirelessStatusBody(wireless) },
                        buttons = { WirelessActiveButtons(wireless, wirelessActions) },
                    )
                }
            }
            else -> if (wide) {
                WideIdle(wired, wireless, identityLoaded, wiredOnly, actions, wirelessActions, carProfile, onOpenReward, Modifier.fillMaxWidth().weight(1f))
            } else {
                Hero(
                    fillHeight,
                    top = { IdleHeader(carProfile) },
                    body = {
                        IdleLines(wireless, wiredOnly)
                        Ways(wiredOnly, wide, Modifier.padding(top = if (LocalCompact.current) 12.dp else 18.dp))
                    },
                    buttons = { IdleButtons(wired, wireless, identityLoaded, wiredOnly, actions, wirelessActions) },
                    support = { SupportChip(onOpenReward) },
                    buttonsFirst = true,
                )
            }
        }
    }
}

/**
 * 车机横屏（宽屏）的空闲页：左边品牌和主按钮，右边两种连法各一行，横着用满整块屏。
 * 竖屏手机上还是上下排（[IdleHeader] + [Hero]），两种比例各用一套，不硬凑。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.WideIdle(
    wired: ConnectionUiState,
    wireless: WirelessUiState,
    identityLoaded: Boolean,
    wiredOnly: Boolean,
    actions: HomeActions,
    wirelessActions: WirelessActions,
    carProfile: CarProfile,
    onOpenReward: () -> Unit,
    modifier: Modifier,
) {
    val compact = LocalCompact.current
    BoxWithConstraints(modifier) {
        // 车机屏大多又宽又矮（1280×480dp 这种），高度不够时把品牌区压成一行，保证主按钮完整露出来。
        val tight = maxHeight < 320.dp
        // 更矮的卡片（手机横屏 890×400dp 那种，卡片只剩一百多 dp）：品牌区整个省掉，
        // 只留车辆标识和两个按钮——应用名在页面标题栏里已经有了，不重复占高。
        val ultraShort = maxHeight < 200.dp
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 28.dp else 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (ultraShort) {
                    CarChip(carProfile)
                    Spacer(Modifier.height(10.dp))
                } else if (tight) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppMark()
                        Text(
                            stringResource(R.string.app_name),
                            style = UiType.title(compact).copy(fontSize = 24.sp),
                            color = Palette.Text,
                            maxLines = 1,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    CarChip(carProfile, Modifier.padding(top = 12.dp))
                    Spacer(Modifier.height(14.dp))
                } else {
                    AppMark()
                    Text(
                        stringResource(R.string.app_name),
                        style = UiType.title(compact).copy(fontSize = if (compact) 26.sp else 34.sp),
                        color = Palette.Text,
                        maxLines = 1,
                        modifier = Modifier.padding(top = if (compact) 10.dp else 16.dp),
                    )
                    Text(
                        stringResource(R.string.home_tagline),
                        style = UiType.cardText(compact).copy(fontSize = if (compact) 12.sp else 14.sp),
                        color = Palette.Muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    CarChip(carProfile, Modifier.padding(top = if (compact) 8.dp else 12.dp))
                    Spacer(Modifier.height(if (compact) 14.dp else 22.dp))
                }
                CompositionLocalProvider(LocalCenteredText provides true) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IdleButtons(wired, wireless, identityLoaded, wiredOnly, actions, wirelessActions)
                        // 又宽又矮的车机屏，卡片高度紧，支持入口并到按钮那一行，不额外占一行。
                        if (tight) SupportChip(onOpenReward, Modifier.align(Alignment.CenterVertically), short = ultraShort)
                    }
                    if (!tight) {
                        Spacer(Modifier.height(if (compact) 10.dp else 14.dp))
                        SupportChip(onOpenReward)
                    }
                }
            }
            Column(
                Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = if (tight) Arrangement.Center else Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
            ) {
                if (!tight) Spacer(Modifier.height(1.dp))
                Ways(wiredOnly, wide = false, modifier = Modifier.fillMaxWidth())
                if (!tight) {
                    CompositionLocalProvider(LocalCenteredText provides false) {
                        IdleLines(wireless, wiredOnly)
                    }
                }
            }
        }
    }
}

/** 空闲时的头：大图标、应用名、一句话，像 App 首页。 */
@Composable
private fun IdleHeader(carProfile: CarProfile) {
    val compact = LocalCompact.current
    AppMark()
    Text(
        stringResource(R.string.app_name),
        style = UiType.title(compact),
        color = Palette.Text,
        modifier = Modifier.padding(top = if (compact) 12.dp else 16.dp),
    )
    Text(
        stringResource(R.string.home_tagline),
        style = UiType.cardText(compact).copy(fontSize = if (compact) 13.sp else 14.sp),
        color = Palette.Muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 6.dp),
    )
    CarChip(carProfile, Modifier.padding(top = if (compact) 10.dp else 14.dp))
}

/**
 * 居中的一屏：[top]（大图标和状态，或两种连法），[body]（说明），[buttons]。[buttonsFirst] 时按钮紧跟在 [top] 下面、
 * 说明放最后（空闲时「开始连接」要显眼）。[fillHeight] 时在卡片里上下居中，内容多了能滚动。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.Hero(
    fillHeight: Boolean,
    top: @Composable ColumnScope.() -> Unit,
    body: @Composable ColumnScope.() -> Unit,
    buttons: @Composable () -> Unit,
    support: @Composable (() -> Unit)? = null,
    buttonsFirst: Boolean = false,
) {
    val compact = LocalCompact.current
    val gap = if (compact) 14.dp else 24.dp
    val buttonRow: @Composable () -> Unit = {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { buttons() }
    }
    val content: @Composable ColumnScope.() -> Unit = {
        top()
        Spacer(Modifier.height(gap))
        CompositionLocalProvider(LocalCenteredText provides true) {
            if (buttonsFirst) {
                buttonRow()
                if (support != null) {
                    Spacer(Modifier.height(if (compact) 10.dp else 12.dp))
                    support()
                }
                Spacer(Modifier.height(gap / 2))
                body()
            } else {
                body()
                Spacer(Modifier.height(gap))
                buttonRow()
                if (support != null) {
                    Spacer(Modifier.height(if (compact) 10.dp else 12.dp))
                    support()
                }
            }
        }
    }
    if (fillHeight) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                content = content,
            )
        }
    } else {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/** 进行中的状态：大图标，下面状态（「等待插线」「正在连接」「投屏中」……）。 */
@Composable
private fun StatusHead(glyph: ImageVector, title: String, titleColor: Color) {
    val compact = LocalCompact.current
    IconTile(glyph, large = true)
    Text(
        title,
        style = UiType.cardTitle(compact),
        color = titleColor,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = if (compact) 10.dp else 16.dp),
    )
}

/** 两种连法：一条一行（宽屏并排），每种一行图标、名称、一句话、箭头。 */
@Composable
private fun Ways(wiredOnly: Boolean, wide: Boolean, modifier: Modifier = Modifier) {
    val scan: @Composable (Modifier) -> Unit = { m ->
        WayTile(Glyphs.Wifi, stringResource(R.string.home_way_scan_title), stringResource(R.string.home_way_scan_text), m)
    }
    val cable: @Composable (Modifier) -> Unit = { m ->
        WayTile(
            Glyphs.Plug,
            stringResource(R.string.home_way_cable_title),
            stringResource(if (wiredOnly) R.string.home_way_cable_text_only else R.string.home_way_cable_text),
            m,
        )
    }
    when {
        wiredOnly -> cable(modifier.widthIn(max = WAY_TILE_MAX).fillMaxWidth())
        wide -> Row(
            modifier.widthIn(max = WAY_TILE_MAX * 2 + 16.dp).fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            scan(Modifier.weight(1f).fillMaxHeight())
            cable(Modifier.weight(1f).fillMaxHeight())
        }
        else -> Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            scan(Modifier.fillMaxWidth())
            cable(Modifier.fillMaxWidth())
        }
    }
}

private val WAY_TILE_MAX = 380.dp

/** 一种连法：左边渐变图标，中间名称和一句话，右边箭头。 */
@Composable
private fun WayTile(glyph: ImageVector, title: String, text: String, modifier: Modifier) {
    val compact = LocalCompact.current
    Row(
        modifier
            .clip(RoundedCornerShape(if (compact) 16.dp else 18.dp))
            .background(Palette.SegmentBackground)
            .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = if (compact) 12.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
    ) {
        IconTile(glyph)
        Column(Modifier.weight(1f)) {
            Text(title, style = UiType.rowTitle(compact), color = Palette.Text, maxLines = 1)
            Text(
                text,
                style = UiType.rowSummary(compact),
                color = Palette.Muted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(Glyphs.Chevron, contentDescription = null, tint = Palette.Muted, modifier = Modifier.size(18.dp))
    }
}

/** 空闲时的小字：车机蓝牙和无线方式（或只用数据线），自动连接的情况（只是说明的那些）。要处理的事在上方提示条里。 */
@Composable
private fun IdleLines(wireless: WirelessUiState, wiredOnly: Boolean) {
    if (wiredOnly) {
        Line(stringResource(R.string.home_connect_wired_only_note), Palette.Muted)
    } else {
        Line(stringResource(R.string.wireless_tagline) + " " + wirelessNetworkText(wireless), Palette.Muted)
        WirelessIdleLines(wireless)
    }
}

/**
 * 空闲时要车主注意的事，放在卡片上方的琥珀色提示条里：上次连接为什么结束、为什么开始不了、自动连接缺什么
 * （缺的能直接去处理时带一个按钮）。连接进行中这些写在卡片里。
 */
@Composable
private fun HomeBanners(
    wired: ConnectionUiState,
    wireless: WirelessUiState,
    wiredOnly: Boolean,
    actions: WirelessActions,
    modifier: Modifier,
) {
    if (wired.phase != Phase.IDLE || wireless.phase != WirelessPhase.IDLE) return
    val wiredNotice = wired.notice?.let { noticeText(it) }
    val wirelessNotice = wireless.notice?.takeUnless { wiredOnly || it == WirelessNotice.WiredOnly }?.let { wirelessNoticeText(it) }
    // 缺身份参数由上面的身份提示卡片说，不重复。
    val hold = wireless.autoHold?.takeIf { !wiredOnly && it.needsAction() && it != AutoHold.IDENTITY_MISSING }
    val holdText = hold?.let { wirelessAutoHoldText(it) }
    if (wiredNotice == null && wirelessNotice == null && holdText == null) return
    // 同一句话可能同时来自有线的提示、无线的提示和自动连接的缺项，只留一条（带按钮的那条优先）。
    val actionOf = when (hold) {
        AutoHold.OVERLAY_MISSING, AutoHold.UI_NOT_SHOWN, AutoHold.BLUETOOTH_ADDRESS_MISSING ->
            stringResource(R.string.home_banner_open_settings) to actions.onOpenSettings
        AutoHold.BLUETOOTH_OFF -> stringResource(R.string.wireless_action_enable_bt) to actions.onEnableBluetooth
        AutoHold.PERMISSIONS_MISSING -> stringResource(R.string.wireless_action_grant) to actions.onStart
        else -> null to null
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 自动连接的缺项最要紧，说了就不再重复其它两句意思相近的提示。
        if (holdText != null) {
            WarnBanner(holdText, action = actionOf.first, onAction = actionOf.second)
        } else {
            wiredNotice?.let { WarnBanner(it) }
            wirelessNotice?.let { WarnBanner(it) }
        }
    }
}

@Composable
private fun IdleButtons(
    wired: ConnectionUiState,
    wireless: WirelessUiState,
    identityLoaded: Boolean,
    wiredOnly: Boolean,
    actions: HomeActions,
    wirelessActions: WirelessActions,
) {
    when {
        wired.notice == Notice.VpnConsentRequired -> PillButton(stringResource(R.string.action_grant_vpn), actions.onGrantVpn, wide = true)
        wired.notice is Notice.TrustStoreCorrupt ->
            PillButton(stringResource(R.string.action_reset_trust), actions.onResetTrustStore, wide = true)
        else -> {
            // 手机插着却没在连（点过停止、还没同意 VPN 授权、插线时界面没开）：给一个连它的按钮，不用拔了重插。
            val plugged = remember(wired.phase, wired.notice, wireless.phase) { actions.phonePlugged() }
            if (plugged) {
                PillButton(stringResource(R.string.home_connect_plugged), actions.onStart, primary = wiredOnly, wide = wiredOnly)
            }
            if (!wiredOnly) WirelessIdleButtons(wireless, identityLoaded, wirelessActions)
        }
    }
}

/** 有线连接中的正文：现在在做什么，配对时一排连接码，要注意的事。 */
@Composable
private fun WiredBody(state: ConnectionUiState, warning: Boolean) {
    val compact = LocalCompact.current
    BodyText(phaseHint(state), if (warning) Palette.Warn else Palette.Text2)
    val pin = state.pinCode
    if (state.phase == Phase.PAIRING && pin != null) {
        BoxWithConstraints(
            Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(top = 14.dp),
        ) {
            val (box, gap) = QrPinLayout.pinRow(
                maxWidth.value,
                pin.length,
                if (compact) QrPinLayout.PIN_BOX_COMPACT else QrPinLayout.PIN_BOX,
            )
            PinBoxes(pin, box.dp, gap.dp, Modifier.fillMaxWidth(), description = stringResource(R.string.home_pin_description, pin))
        }
    }
    state.notice?.let { Line(noticeText(it), Palette.Warn) }
}

@Composable
private fun WiredButtons(state: ConnectionUiState, actions: HomeActions, onShowProjection: () -> Unit) {
    if (state.phase == Phase.PROJECTING) {
        PillButton(stringResource(R.string.action_show_projection), onShowProjection)
    }
    if (state.phase == Phase.REPLUG_REQUIRED) {
        PillButton(stringResource(R.string.action_retry_now), actions.onRetryNow, primary = false)
    }
    PillButton(
        stringResource(R.string.action_stop),
        actions.onStop,
        primary = false,
        enabled = state.phase != Phase.STOPPING,
    )
}

/** 「支持一下作者」：主按钮下面的一枚浅色药丸，点开是微信赞赏码。够看得见，也不跟「开始连接」抢戏。 */
@Composable
private fun SupportChip(onClick: () -> Unit, modifier: Modifier = Modifier, short: Boolean = false) {
    val compact = LocalCompact.current
    val tint = if (Palette.dark) Palette.Heart.copy(alpha = 0.22f) else Palette.Heart.copy(alpha = 0.10f)
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint)
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (short) 12.dp else if (compact) 14.dp else 16.dp,
                vertical = if (compact) 7.dp else 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Glyphs.Heart,
            contentDescription = null,
            tint = Palette.Heart,
            modifier = Modifier.size(if (compact) 15.dp else 16.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            stringResource(if (short) R.string.home_support_short else R.string.home_support_author),
            style = UiType.hint.copy(fontSize = if (compact) 12.sp else 13.sp, fontWeight = FontWeight.Medium),
            color = Palette.Heart,
            maxLines = 1,
        )
    }
}

/** 页脚：左边当前模式，右边版本。 */
@Composable
private fun HomeFooter(
    prefs: WirelessPreferences,
    modifier: Modifier = Modifier,
) {
    val compact = LocalCompact.current
    val style = UiType.footer(compact)
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = if (compact) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.home_mode, modeSummary(prefs)),
            style = style,
            color = Palette.Muted,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Text(stringResource(R.string.home_version, BuildConfig.VERSION_NAME), style = style, color = Palette.Muted)
    }
}

/** 当前模式一句话：「无线 + 有线」或「只用数据线」，后面接开着的自动连接选项。首页页脚和设置页底部共用。 */
@Composable
internal fun modeSummary(prefs: WirelessPreferences): String {
    if (prefs.wiredOnly) return stringResource(R.string.home_mode_wired_only)
    val parts = mutableListOf(stringResource(R.string.home_mode_both))
    if (prefs.connectOnBluetooth) parts += stringResource(R.string.home_mode_connect_on_bt)
    return parts.joinToString(" · ")
}
