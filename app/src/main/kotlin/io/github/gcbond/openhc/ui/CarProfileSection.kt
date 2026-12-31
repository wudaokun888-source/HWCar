package io.github.gcbond.openhc.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.gcbond.openhc.settings.AppSettings
import io.github.gcbond.openhc.settings.CarDetector
import io.github.gcbond.openhc.settings.CarProfile
import io.github.gcbond.openhc.settings.CarProfiles
import io.github.gcbond.openhc.settings.CarSupport

/**
 * 设置页里的「我的车」：显示当前车型，点一行进车型清单去换。
 * 车型只决定界面上的品牌标记和备注，不参与 HiCar 协议，换车不会影响已经能连的通路。
 */
@Composable
internal fun CarProfileSection(
    current: CarProfile,
    onOpenPicker: () -> Unit,
    onPickProfile: (CarProfile) -> Unit,
) {
    val context = LocalContext.current
    // 只在进这一页时读一次：Build / 系统属性 / 蓝牙名都是常量级开销，不会卡界面。
    val detected = remember { CarDetector.detect(context) }
    SettingsGroup("我的车") {
        GroupRow(spacing = 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CarMark(current, size = 44.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    RowTitle(current.title)
                    RowDescription(current.year + " · " + current.support.label)
                }
            }
            RowDescription("只影响界面上的品牌标记，不影响连接；换车直接换一个即可。")
        }
        ValueRow(
            title = "自动识别本机车型",
            value = detected.profile?.shortTitle ?: "未识别",
            description = when {
                detected.profile != null ->
                    detected.evidence.take(2).joinToString(" · ") + "；点一下用这个结果"
                detected.evidence.isEmpty() -> "这台车机没报出型号，手动选一个即可"
                else -> "车机型号里没有品牌信息（" + detected.evidence.take(2).joinToString(" · ") + "），手动选一个即可"
            },
            onClick = { detected.profile?.let(onPickProfile) },
        )
        ValueRow(
            title = "选择车型",
            value = current.model,
            description = "内置 ${CarProfiles.ALL.size} 个车型，凯迪拉克排在最前",
            onClick = onOpenPicker,
        )
    }
}

/**
 * 车型清单整页：[onPick] 选中后回上一页。窄屏一列、宽屏分成两列排，上面一个搜索框，
 * 凯迪拉克单独一组放最前，其余品牌按拼音排。
 */
@Composable
internal fun CarPickerScreen(
    currentId: String,
    onPick: (CarProfile) -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val needle = query.trim()
    val cadillac = remember(needle) { filter(CarProfiles.CADILLAC, needle) }
    val others = remember(needle) { filter(CarProfiles.OTHERS, needle) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .systemBarsPadding()
            .imePadding(),
    ) {
        val compact = maxHeight < Dimens.CompactHeight
        val side = when {
            maxWidth >= 1000.dp -> 48.dp
            maxWidth >= Dimens.WIDE_PAGE_MIN -> Dimens.PageSide
            else -> Dimens.PageSideNarrow
        }
        val twoColumns = maxWidth - side * 2 >= 900.dp
        val roomy = maxHeight >= 420.dp
        CompositionLocalProvider(LocalCompact provides compact) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = side),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = if (compact) 10.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TopBarButton("返回", onBack, glyph = Glyphs.Back)
                    Spacer(Modifier.width(16.dp))
                    Text(
                        "选择车型",
                        style = UiType.title(compact).copy(fontSize = 28.sp),
                        color = Palette.Text,
                        maxLines = 1,
                    )
                }
                if (roomy) {
                    Text(
                        "HiCar 接收端不挑车型，只要车机是安卓、能装 APK 就能收；这里选的车型只决定首页显示哪个品牌的标记。",
                        style = UiType.footer(compact),
                        color = Palette.Muted,
                        modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                }
                SearchField(query, { query = it }, Modifier.fillMaxWidth())
                if (twoColumns) {
                    Row(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                    ) {
                        CarColumn(
                            Modifier.weight(1f),
                            "凯迪拉克",
                            cadillac,
                            currentId,
                            onPick,
                        )
                        CarColumn(
                            Modifier.weight(1f),
                            "其他品牌",
                            others,
                            currentId,
                            onPick,
                        )
                    }
                } else {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CarGroup("凯迪拉克", cadillac, currentId, onPick)
                        CarGroup("其他品牌", others, currentId, onPick)
                        if (cadillac.isEmpty() && others.isEmpty()) {
                            Text(
                                "没有匹配的车型，换个词试试，或者直接选「其他车型」。",
                                style = UiType.rowDesc(compact),
                                color = Palette.Muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun filter(list: List<CarProfile>, needle: String): List<CarProfile> =
    if (needle.isEmpty()) {
        list
    } else {
        val q = needle.lowercase()
        list.filter { it.brand.lowercase().contains(q) || it.model.lowercase().contains(q) }
    }

/** 宽屏的一列：组标题固定在上面，下面的清单自己滚。 */
@Composable
private fun CarColumn(
    modifier: Modifier,
    title: String,
    list: List<CarProfile>,
    currentId: String,
    onPick: (CarProfile) -> Unit,
) {
    Column(modifier.fillMaxHeight()) {
        Text(
            title,
            style = UiType.groupTitle(LocalCompact.current),
            color = Palette.Muted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        if (list.isEmpty()) {
            Text(
                "没有匹配的车型",
                style = UiType.rowDesc(LocalCompact.current),
                color = Palette.Muted,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
        } else {
            CardBox(Modifier.weight(1f)) {
                Column(
                    Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    for (profile in list) CarRow(profile, profile.id == currentId) { onPick(profile) }
                }
            }
        }
    }
}

/** 窄屏的一组：标题 + 卡片，整组跟着外层的滚动走。 */
@Composable
private fun CarGroup(
    title: String,
    list: List<CarProfile>,
    currentId: String,
    onPick: (CarProfile) -> Unit,
) {
    if (list.isEmpty()) return
    SettingsGroup(title) {
        for (profile in list) CarRow(profile, profile.id == currentId) { onPick(profile) }
    }
}

/** 车型清单的一行：品牌标记、品牌 + 车系、年款与兼容标记，选中那行右边打勾。 */
@Composable
private fun CarRow(profile: CarProfile, selected: Boolean, onPick: () -> Unit) {
    val compact = LocalCompact.current
    Row(
        Modifier
            .fillMaxWidth()
            .groupDivider()
            .clickable(role = Role.Button, onClick = onPick)
            .padding(horizontal = 20.dp, vertical = if (compact) 10.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CarMark(profile, size = if (compact) 34.dp else 38.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            RowTitle(profile.title)
            Text(
                (if (profile.year == "—") profile.support.label else "${profile.year} · ${profile.support.label}"),
                style = UiType.rowDesc(compact),
                color = supportColor(profile.support),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.widthIn(min = 28.dp), contentAlignment = Alignment.CenterEnd) {
            if (selected) {
                Icon(Glyphs.Check, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(22.dp))
            }
        }
    }
}

private fun supportColor(support: CarSupport): Color = when (support) {
    CarSupport.TESTED -> Palette.Accent
    CarSupport.ANDROID -> Palette.Muted
    CarSupport.LIMITED -> Palette.Warn
}

/**
 * 车型的品牌标记：有车标就画真车标（白底圆角块，车标等比放在中间），
 * 没收录的品牌回退成首字 + 渐变块，保证列表里每个车型都有个方块。
 */
@Composable
internal fun CarMark(profile: CarProfile, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val logo = brandLogoRes(profile.brand)
    val painter = logo?.let { painterResource(it) }
    val box = if (logo != null) {
        painter?.let {
            val i = it.intrinsicSize
            val ratio = if (i.height > 0f) (i.width / i.height) else 1f
            Modifier.size(size * ratio.coerceIn(0.62f, 1.85f), size)
        } ?: Modifier.size(size)
    } else {
        Modifier.size(size)
    }
    val tile = if (logo != null) {
        Modifier.background(Color.White)
    } else {
        Modifier.background(Brush.linearGradient(Palette.BrandGradient))
    }
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier
            .then(box)
            .clip(shape)
            .then(tile)
            // 车标图是深色线条压在白底上的，白块在浅色主题里没有边界、像漏了底色，
            // 补一圈分隔线把它做成一块明确的“标记”（HIG 用分隔线而不是阴影划分层次）。
            .then(if (logo != null) Modifier.border(1.dp, Palette.Divider, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null) {
            Image(
                painter = painter,
                contentDescription = profile.brand,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(0.92f),
            )
        } else {
            Text(
                profile.mark,
                style = TextStyle(fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
    }
}

/** 首页上的车型标记：真车标 + 品牌 / 车系两行。 */
@Composable
internal fun CarChip(profile: CarProfile, modifier: Modifier = Modifier) {
    val compact = LocalCompact.current
    Row(
        modifier
            .clip(RoundedCornerShape(if (compact) 14.dp else 16.dp))
            .background(Palette.Card)
            .padding(
                start = if (compact) 8.dp else 10.dp,
                end = if (compact) 14.dp else 18.dp,
                top = if (compact) 7.dp else 9.dp,
                bottom = if (compact) 7.dp else 9.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CarMark(profile, size = if (compact) 34.dp else 40.dp)
        Spacer(Modifier.width(if (compact) 9.dp else 11.dp))
        Column {
            Text(
                profile.brand,
                style = UiType.rowTitle(compact).copy(fontSize = if (compact) 14.sp else 16.sp),
                color = Palette.Text,
                maxLines = 1,
            )
            Text(
                profile.model,
                style = UiType.rowDesc(compact).copy(fontSize = if (compact) 11.sp else 12.sp),
                color = Palette.Text2,
                maxLines = 1,
            )
        }
    }
}

/** 车型清单上的搜索框：左边放大镜，输入即过滤。 */
@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val compact = LocalCompact.current
    Row(
        modifier
            .height(if (compact) 44.dp else 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Card)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Glyphs.Search, contentDescription = null, tint = Palette.Muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("搜索品牌或车系", style = UiType.rowDesc(compact), color = Palette.Muted)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = UiType.rowTitle(compact).copy(color = Palette.Text),
                cursorBrush = SolidColor(Palette.Accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Text(
                "清空",
                style = UiType.hint.copy(fontSize = 13.sp),
                color = Palette.Accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onChange("") }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
