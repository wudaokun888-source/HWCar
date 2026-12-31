package io.github.gcbond.openhc.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.gcbond.openhc.BuildConfig
import io.github.gcbond.openhc.R
import io.github.gcbond.openhc.connection.ScreenSpec
import io.github.gcbond.openhc.settings.AppSettings
import io.github.gcbond.openhc.settings.CarProfile
import io.github.gcbond.openhc.settings.CarProfiles

/** 内容宽到这个值才在左边排分类目录。 */
private val RAIL_MIN = 700.dp

/**
 * 设置页：顶栏左边「返回」和「设置」，正中深浅色切换，右边一句生效说明。宽屏左边是分类目录（画面、连接方式、启动、
 * 声音、方向盘按键、诊断），右边只显示选中的那一类；窄屏不排目录，各组从上到下排一列。版本行在最下面。
 * 大部分设置下次连接时生效，个别项（自动连接、开机启动等）在各自说明里写了；回首页时有连接正用着旧设置会弹框提醒
 * （见 [io.github.gcbond.openhc.settings.ReconnectReminder]）。
 *
 * 每个小节是独立的 composable，画一个分组（[SettingsGroup]）或分组里的一行；新加的行放进对应的分组里，
 * 新的分组放进 [SettingsCategory] 和 [CategoryContent]。
 */
@Composable
internal fun SettingsScreen(
    settings: AppSettings,
    screen: ScreenSpec,
    systemBluetoothAddress: String?,
    onBack: () -> Unit,
) {
    val wireless = rememberWirelessSettingsState()
    var carProfileId by rememberSaveable { mutableStateOf(settings.carProfileId) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val carProfile = CarProfiles.byId(carProfileId)
    val openPicker: () -> Unit = { pickerOpen = true }
    var rewardOpen by rememberSaveable { mutableStateOf(false) }
    val openReward: () -> Unit = { rewardOpen = true }
    val applyProfile: (CarProfile) -> Unit = { picked ->
        settings.carProfileId = picked.id
        carProfileId = picked.id
    }
    if (rewardOpen) RewardDialog(onDismiss = { rewardOpen = false })
    if (pickerOpen) {
        CarPickerScreen(
            currentId = carProfileId,
            onPick = { picked ->
                settings.carProfileId = picked.id
                carProfileId = picked.id
                pickerOpen = false
            },
            onBack = { pickerOpen = false },
        )
        return
    }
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
        val rail = maxWidth - side * 2 >= RAIL_MIN
        val content: @Composable ColumnScope.(SettingsCategory) -> Unit = { category ->
            CategoryContent(category, settings, screen, systemBluetoothAddress, wireless, carProfile, openPicker, openReward, applyProfile)
        }
        CompositionLocalProvider(LocalCompact provides compact) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = side),
            ) {
                SettingsTopBar(onBack, Modifier.padding(top = if (compact) 8.dp else Dimens.Space3))
                Text(
                    stringResource(R.string.settings_apply_hint),
                    style = UiType.footnote,
                    color = Palette.Muted,
                    modifier = Modifier.padding(top = Dimens.Space1)
                        .then(if (rail) Modifier.widthIn(max = 320.dp) else Modifier.fillMaxWidth()),
                )
                if (rail) {
                    var selected by rememberSaveable { mutableStateOf(SettingsCategory.PICTURE) }
                    Row(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = if (compact) 12.dp else 20.dp),
                    ) {
                        Column(
                            Modifier
                                .width(if (compact) 180.dp else 220.dp)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .selectableGroup(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            for (category in SettingsCategory.values()) {
                                NavItem(category, category == selected) { selected = category }
                            }
                        }
                        Spacer(Modifier.width(if (compact) 16.dp else 24.dp))
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 16.dp),
                        ) {
                            CompositionLocalProvider(LocalGroupTitles provides false) { content(selected) }
                            VersionFooter()
                        }
                    }
                } else {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) Dimens.Space4 else Dimens.Space6),
                    ) {
                        for (category in SettingsCategory.values()) content(category)
                        VersionFooter()
                    }
                }
            }
        }
    }
}

/** 设置的分类：左边目录的一项，对应一个分组。 */
private enum class SettingsCategory(val label: String) {
    CAR("我的车"),
    PICTURE("画面"),
    CONNECTION("连接方式"),
    STARTUP("启动"),
    AUDIO("声音"),
    KEYS("方向盘按键"),
    ABOUT("关于"),
}

private fun SettingsCategory.glyph(): ImageVector = when (this) {
    SettingsCategory.CAR -> Glyphs.Car
    SettingsCategory.PICTURE -> Glyphs.Monitor
    SettingsCategory.CONNECTION -> Glyphs.Wifi
    SettingsCategory.STARTUP -> Glyphs.Power
    SettingsCategory.AUDIO -> Glyphs.Speaker
    SettingsCategory.KEYS -> Glyphs.Wheel
    SettingsCategory.ABOUT -> Glyphs.Document
}

/** 一类设置的内容。 */
@Composable
private fun CategoryContent(
    category: SettingsCategory,
    settings: AppSettings,
    screen: ScreenSpec,
    systemBluetoothAddress: String?,
    wireless: WirelessSettingsState,
    carProfile: CarProfile,
    onOpenCarPicker: () -> Unit,
    onOpenReward: () -> Unit,
    onPickProfile: (CarProfile) -> Unit,
) {
    when (category) {
        SettingsCategory.CAR -> CarProfileSection(carProfile, onOpenCarPicker, onPickProfile)
        SettingsCategory.PICTURE -> PictureSettingsSection(settings, screen)
        SettingsCategory.CONNECTION -> SettingsGroup(stringResource(R.string.settings_group_connection)) {
            PreferredConnectionSetting(wireless)
            WiredOnlySetting(wireless)
            WirelessModeSetting(wireless)
            BluetoothAddressSection(settings, systemBluetoothAddress)
            LePairingSetting()
            UsbAutoConnectSettingsSection()
            RestoreWifiSetting()
        }
        SettingsCategory.STARTUP ->
            BootStartSettingsSection(autoConnect = wireless.connectOnBluetooth && !wireless.wiredOnly) {
                ConnectOnBluetoothSetting(wireless)
            }
        SettingsCategory.AUDIO -> AudioSettingsSection()
        SettingsCategory.KEYS -> MediaKeySettingsSection()
        SettingsCategory.ABOUT -> {
            AboutSection(onOpenReward)
            Spacer(Modifier.size(16.dp))
            DiagnosticsSettingsSection()
        }
    }
}

/**
 * 左边目录的一项：HIG 侧边栏的选中观感——8pt 圆角、淡蓝底、主色图标与文字，未选中是正文色；
 * 行高 44pt（命中区下限），图标 18pt 与文字同高（sidebars.md › Best practices）。
 */
@Composable
private fun NavItem(category: SettingsCategory, selected: Boolean, onClick: () -> Unit) {
    val compact = LocalCompact.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(
        when {
            selected -> Palette.NavSelected
            pressed -> if (Palette.dark) Color(0x14FFFFFF) else Color(0x0F000000)
            else -> Color.Transparent
        },
        if (LocalMotionEnabled.current) tween(Motion.FAST_MS) else snap(),
        label = "目录选中",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) Dimens.RowMinHeight else Dimens.RowMinHeightWide)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .selectable(
                selected = selected,
                role = Role.Tab,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = Dimens.Space3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            category.glyph(),
            contentDescription = null,
            tint = if (selected) Palette.Accent else Palette.Text2,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(Dimens.Space2))
        Text(
            category.label,
            style = UiType.body.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) Palette.NavSelectedText else Palette.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 顶栏：左边返回按钮 + 内联标题「设置」（HIG 导航栏标题 17pt Semibold），右边深浅色切换。
 * 「下次连接生效」的说明从顶栏挪到列表上方一行 Footnote——它是页面级提示，不该和导航控件挤在一行
 * （layout.md › Visual hierarchy：按重要度排序，导航控件与说明分属两层）。
 */
@Composable
private fun SettingsTopBar(onBack: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val narrow = maxWidth < 520.dp
        TopBar(
            start = {
                if (narrow) {
                    TopBarIconButton(Glyphs.Back, stringResource(R.string.action_back), onBack)
                    Spacer(Modifier.width(Dimens.Space2))
                } else {
                    TopBarButton(stringResource(R.string.action_back), onBack, glyph = Glyphs.Back)
                    Spacer(Modifier.width(Dimens.Space3))
                }
                Text(
                    stringResource(R.string.settings_title),
                    style = UiType.headline,
                    color = Palette.Text,
                    maxLines = 1,
                )
            },
            end = { ThemeToggle() },
        )
    }
}

/** 最下面的版本行。 */
@Composable
private fun VersionFooter() {
    Text(
        stringResource(R.string.home_version, BuildConfig.VERSION_NAME) + "\n" + stringResource(R.string.home_tagline),
        style = UiType.footnote,
        color = Palette.Muted,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Dimens.Space6),
    )
}
