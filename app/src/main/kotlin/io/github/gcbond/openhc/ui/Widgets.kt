package io.github.gcbond.openhc.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.gcbond.openhc.R
import kotlinx.coroutines.delay

// 首页、设置页、无线页共用的控件。全部自己画（不用系统开关、单选框），深浅两套配色下样子才可控。
//
// 尺寸与结构照 Apple HIG：命中区 ≥44×44pt、行高 ≥44pt、间距走 4pt 栅格、控件比例按 HIG 给出的实物尺寸
// （开关 51×31、分段控件的滑块浮在底槽上、导航栏按钮无边框）。伪代码层面的要求见各控件注释里的引用。

// ------------------------------------------------------------------ 页面骨架

/** 页面标题（首页的应用名、设置页的「设置」）：Large Title 34pt，矮屏降到 Title 1 28pt。 */
@Composable
internal fun PageTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = UiType.title(LocalCompact.current),
        color = Palette.Text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** 首页上的品牌标记：华为花瓣 + HarmonyOS 字标，横排；深色主题用白色字标。 */
@Composable
internal fun AppMark(modifier: Modifier = Modifier) {
    val compact = LocalCompact.current
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        Image(
            painter = painterResource(R.drawable.brand_huawei),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(if (compact) 22.dp else 28.dp),
        )
        Image(
            painter = painterResource(
                if (Palette.dark) R.drawable.brand_harmonyos_light else R.drawable.brand_harmonyos_dark,
            ),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(if (compact) 11.dp else 14.dp),
        )
    }
}

/**
 * 导航栏上的文字按钮（「设置」「返回」）：HIG 的工具栏按钮没有底、没有边框，只有主色文字，
 * 命中区靠 44pt 的容器给足（buttons.md › Best practices：hit region at least 44x44 pt）。
 */
@Composable
internal fun TopBarButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, glyph: ImageVector? = null) {
    Row(
        modifier
            .heightIn(min = Dimens.NavBarHeight)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = Palette.Accent),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = if (glyph != null) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        if (glyph != null) Icon(glyph, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(18.dp))
        Text(text, style = UiType.navAction, color = Palette.Accent, maxLines = 1)
    }
}

/** 只有图标的导航栏按钮：44×44 命中区，图标 22pt，主色，无底色（toolbars.md › Best practices）。 */
@Composable
internal fun TopBarIconButton(glyph: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(Dimens.NavBarHeight)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = Palette.Accent),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(glyph, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(22.dp))
    }
}

/**
 * 导航栏：左边 [start]，右边 [end]。高度按 HIG 44pt，两端都贴页边，中间留空——
 * 页面身份由下面的 Large Title（首页）或内联标题（设置页）承担，导航栏里不再重复放品牌标记
 * （layout.md › Visual hierarchy：标题定身份，栏内只放导航动作）。
 * 两端的控件各自带 44pt 命中区，组内间距 8–16pt。
 */
@Composable
internal fun TopBar(start: @Composable RowScope.() -> Unit, end: @Composable RowScope.() -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = Dimens.NavBarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, content = start)
        Spacer(Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
            content = end,
        )
    }
}

/**
 * 分组卡片：inset grouped 的容器。12pt 圆角、不加投影——HIG 的分组靠底色分层，不靠阴影
 * （materials.md › Standard materials：内容层用底色，浮层才用材质和阴影）。
 */
@Composable
internal fun CardBox(
    modifier: Modifier = Modifier,
    color: Color = Palette.Card,
    border: Color = Palette.CardBorder,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Dimens.CardRadius)
    Column(
        modifier
            .clip(shape)
            .background(color)
            .then(if (border.alpha > 0f) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(if (LocalCompact.current) Dimens.CardPaddingCompact else Dimens.CardPadding),
        content = content,
    )
}

/** 卡片左上角的图标：渐变圆角方块里一个白色图标（和桌面图标一套色，属品牌表达，见 branding.md）。 */
@Composable
internal fun IconTile(glyph: ImageVector, modifier: Modifier = Modifier, large: Boolean = false) {
    val compact = LocalCompact.current
    val tile = when {
        large && !compact -> 76.dp
        large || !compact -> 56.dp
        else -> 44.dp
    }
    Box(
        modifier
            .size(tile)
            .clip(RoundedCornerShape(tile * 0.23f))
            .background(Brush.linearGradient(Palette.BrandGradient)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(glyph, contentDescription = null, tint = Color.White, modifier = Modifier.size(tile * 0.5f))
    }
}

/**
 * 要车主处理的事：琥珀色的一条内联提示。HIG 没有「横幅」这个控件，但内联提示必须满足两点：
 * 不打断当前任务（modality.md：只有真正需要打断时才用 alert），文字与背景对比度够（accessibility.md › Vision）。
 */
@Composable
internal fun WarnBanner(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    val compact = LocalCompact.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CardRadius))
            .background(Palette.WarnBackground)
            .padding(horizontal = Dimens.Space4, vertical = if (compact) 10.dp else Dimens.Space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
    ) {
        Icon(Glyphs.Alert, contentDescription = null, tint = Palette.Warn, modifier = Modifier.size(20.dp))
        Text(text, style = UiType.subheadline, color = Palette.Text, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Box(
                Modifier
                    .heightIn(min = Dimens.RowMinHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = Palette.Warn),
                        role = Role.Button,
                        onClick = onAction,
                    )
                    .padding(horizontal = Dimens.Space2),
                contentAlignment = Alignment.Center,
            ) {
                Text(action, style = UiType.headline, color = Palette.Warn, maxLines = 1)
            }
        }
    }
}

// ------------------------------------------------------------------ 按钮

/**
 * 按钮底：统一的按压反馈——按下时轻微缩小、底色压深，这是 HIG 要求的必需反馈
 * （buttons.md › Best practices：Always include a press state for a custom button）。
 * 「减弱动态效果」打开时不缩放。
 */
@Composable
private fun PressableSurface(
    onClick: () -> Unit,
    enabled: Boolean,
    container: Color,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    pressedContainer: Color = container,
    fadeWhenDisabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = LocalMotionEnabled.current
    val bg by animateColorAsState(
        if (pressed) pressedContainer else container,
        if (motion) tween(Motion.FAST_MS) else snap(),
        label = "按钮底色",
    )
    val scale by animateFloatAsState(
        if (pressed && motion) 0.98f else 1f,
        if (motion) tween(Motion.FAST_MS) else snap(),
        label = "按钮缩放",
    )
    Box(
        modifier
            .alpha(if (enabled || !fadeWhenDisabled) 1f else DISABLED_ALPHA)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true, color = Palette.OnAccent),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * 主按钮：连接相关的主要操作（开始连接、回到投屏画面）用 filled 样式——蓝底白字，17pt Semibold，高 50pt，
 * 圆角 12pt；次要操作（停止、重试）用 tinted 样式——灰底主色字。一个页面只留一两个 filled 按钮
 * （buttons.md › Style：keep the number of prominent buttons to one or two per view）。
 */
@Composable
internal fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    wide: Boolean = false,
) {
    val shape = RoundedCornerShape(12.dp)
    val container = if (primary && enabled) Palette.On else Palette.Button
    val pressedContainer = if (primary && enabled) Palette.On.copy(alpha = 0.82f) else Palette.Button.copy(alpha = 0.6f)
    val foreground = when {
        !enabled -> Palette.Muted
        primary -> Palette.OnAccent
        else -> Palette.Accent
    }
    PressableSurface(
        onClick = onClick,
        enabled = enabled,
        container = container,
        pressedContainer = pressedContainer,
        fadeWhenDisabled = false,
        shape = shape,
        modifier = modifier
            .widthIn(min = if (wide) 280.dp else 200.dp)
            .heightIn(min = Dimens.ButtonHeight),
    ) {
        Text(
            text,
            style = UiType.pill,
            color = foreground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = Dimens.Space5),
        )
    }
}

internal enum class ActionKind { NORMAL, PRIMARY, DANGER }

/**
 * 行内、弹框里的小按钮（保存、清除、试听、知道了）：高度 44pt 命中区，圆角 10pt。
 * NORMAL 是 tinted（灰底主色字），PRIMARY 是 filled，DANGER 用红色文字（HIG 的破坏性操作只把文字标红，不铺红底）。
 */
@Composable
internal fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ActionKind = ActionKind.NORMAL,
    enabled: Boolean = true,
) {
    val container: Color
    val foreground: Color
    when (kind) {
        ActionKind.NORMAL -> {
            container = Palette.Button
            foreground = Palette.Accent
        }
        ActionKind.PRIMARY -> {
            container = Palette.On
            foreground = Palette.OnAccent
        }
        ActionKind.DANGER -> {
            container = if (Palette.dark) Color(0x29FF6165) else Color(0x14D70015)
            foreground = Palette.Danger
        }
    }
    PressableSurface(
        onClick = onClick,
        enabled = enabled,
        container = if (enabled) container else Palette.Button,
        pressedContainer = (if (enabled) container else Palette.Button).copy(alpha = 0.7f),
        fadeWhenDisabled = false,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.heightIn(min = Dimens.RowMinHeight),
    ) {
        Text(
            text,
            style = UiType.action,
            color = foreground,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = Dimens.Space4),
        )
    }
}

private const val DISABLED_ALPHA = 0.4f

// ------------------------------------------------------------------ 弹框

/**
 * 弹框：HIG 的 alert 结构——小卡片、标题 17pt Semibold、正文 13pt、底部一排按钮、点框外不关
 * （modality.md › Alerts：只有需要人确认或必须知道的事才弹，别用它承载普通说明）。
 * 车机屏往往又宽又矮（1280×480dp），弹框不超出屏幕，正文字多了在框里滚。
 */
@Composable
internal fun DialogCard(
    title: String,
    onDismiss: () -> Unit,
    dismissOnClickOutside: Boolean = false,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(dismissOnClickOutside = dismissOnClickOutside)) {
        BoxWithConstraints {
            Column(
                Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clip(RoundedCornerShape(Dimens.DialogRadius))
                    .background(Palette.Raised)
                    .padding(Dimens.Space5),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space3),
            ) {
                Text(title, style = UiType.headline, color = Palette.Text)
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
                    content = content,
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = Dimens.Space1)
                        .drawBehind {
                            drawRect(Palette.Divider, size = Size(size.width, 1f))
                        }
                        .padding(top = Dimens.Space3),
                ) {
                    Row(
                        Modifier.align(Alignment.CenterEnd),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                        content = buttons,
                    )
                }
            }
        }
    }
}

/** 弹框正文的一段：Callout 16pt，行高 1.4（HIG 的正文行高，长短句都好读）。 */
@Composable
internal fun DialogText(text: String, color: Color = Palette.Text) {
    Text(
        text,
        style = UiType.callout.copy(lineHeight = 22.sp),
        color = color,
    )
}

// ------------------------------------------------------------------ 连接码

/** 连接码：每位一个圆角方框，数字用系统字，居中对齐（数字不斜体、不加字距）。 */
@Composable
internal fun PinBoxes(pin: String, box: Dp, gap: Dp, modifier: Modifier = Modifier, description: String? = null) {
    val fontSize = with(LocalDensity.current) { (box * PIN_FONT_RATIO).toSp() }
    val style = TextStyle(fontSize = fontSize, letterSpacing = 0.sp, fontWeight = FontWeight.Medium)
    Row(
        modifier.semantics(mergeDescendants = true) { if (description != null) contentDescription = description },
        horizontalArrangement = Arrangement.Center,
    ) {
        for (digit in pin) {
            Box(
                Modifier
                    .padding(horizontal = gap)
                    .size(box)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Palette.PinBox),
                contentAlignment = Alignment.Center,
            ) {
                Text(digit.toString(), style = style, color = Palette.PinText, maxLines = 1)
            }
        }
    }
}

private const val PIN_FONT_RATIO = 0.62f

// ------------------------------------------------------------------ 设置页：分组与行

/** 设置页左边有目录时，目录已经写了分组名，分组不再重复写（见 [SettingsGroup]）。 */
internal val LocalGroupTitles = compositionLocalOf { true }

/**
 * 设置页的一个分组：组名（有目录时不写）、组里各行放在同一个圆角框里，行与行之间一条左侧缩进的细线，
 * 组下面可以跟一句页脚说明（HIG grouped list：header 13pt 次要色、footer 13pt 次要色，分组之间留 24pt）。
 *
 * 行要用下面的 [SwitchRow]、[ChoiceRow]、[CardChoiceRow]、[ValueRow]、[GroupRow]：每一行是一个根节点，
 * 自己在顶上画分隔线，分组把第一行顶上那条裁掉。
 */
@Composable
internal fun SettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val compact = LocalCompact.current
    Column(modifier.fillMaxWidth()) {
        if (LocalGroupTitles.current) {
            Text(
                title,
                style = UiType.groupTitle(compact),
                color = Palette.Muted,
                modifier = Modifier.padding(start = Dimens.RowSide, bottom = Dimens.Space2),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.CardRadius))
                .background(Palette.Card)
                .hideFirstDivider(),
            content = content,
        )
        if (footer != null) {
            Text(
                footer,
                style = UiType.footnote,
                color = Palette.Muted,
                modifier = Modifier.padding(start = Dimens.RowSide, top = Dimens.Space2, end = Dimens.RowSide),
            )
        }
    }
}

/**
 * 分组上面单独一行组名（没有分组框时用，例如首页把两种连法挂在一张卡里）：13pt、次要色，
 * 左边缩进与行内文字对齐（lists-and-tables.md › Section headers）。
 */
@Composable
internal fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = UiType.groupTitle(LocalCompact.current),
        color = Palette.Muted,
        modifier = modifier.fillMaxWidth().padding(start = Dimens.RowSide, bottom = Dimens.Space2),
    )
}

/** 分组下面单独一句页脚说明（没有分组框时用）。 */
@Composable
internal fun SectionFooter(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = UiType.footnote,
        color = Palette.Muted,
        modifier = modifier.fillMaxWidth().padding(horizontal = Dimens.RowSide),
    )
}

/** 组里的一行开关：[名称 ? / 一句话 / 提示]  [滑动开关]，整行可点，点行和点开关都切换。 */
@Composable
internal fun SwitchRow(
    title: String,
    checked: Boolean,
    description: String? = null,
    note: String? = null,
    noteWarn: Boolean = true,
    onNoteClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    summary: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val compact = LocalCompact.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressedBg = rowPressColor()
    val bg by animateColorAsState(
        if (pressed && enabled) pressedBg else Color.Transparent,
        if (LocalMotionEnabled.current) tween(Motion.FAST_MS) else snap(),
        label = "行按压",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .background(bg)
            .groupDivider()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = null,
                onValueChange = onCheckedChange,
            )
            .rowPadding(compact)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowTexts(title, summary, description, note, noteWarn, onNoteClick, Modifier.weight(1f))
        Spacer(Modifier.width(Dimens.Space4))
        PillSwitch(checked, enabled)
    }
}

/**
 * 组里的一行选项：名称、一句话、提示，加一条分段选择。选项少（不超过 [INLINE_OPTIONS_MAX] 个）、宽度够时摆在名称右边，
 * 否则在下面铺满一行。[selected] 为 -1 时都不高亮。
 */
@Composable
internal fun ChoiceRow(
    title: String,
    options: List<String>,
    selected: Int,
    description: String? = null,
    note: String? = null,
    summary: String? = null,
    onSelect: (Int) -> Unit,
) {
    val compact = LocalCompact.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .groupDivider()
            .rowPadding(compact),
    ) {
        val width = maxWidth
        if (options.size <= INLINE_OPTIONS_MAX && width >= INLINE_CHOICE_MIN) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowTexts(title, summary, description, note, true, null, Modifier.weight(1f))
                Spacer(Modifier.width(Dimens.Space4))
                Segmented(options, selected, onSelect, Modifier.widthIn(max = width * 0.55f), fill = false)
            }
        } else {
            Column {
                RowTexts(title, summary, description, note, true, null, Modifier)
                Spacer(Modifier.height(Dimens.Space3))
                Segmented(options, selected, onSelect, Modifier.fillMaxWidth(), fill = true)
            }
        }
    }
}

private const val INLINE_OPTIONS_MAX = 4
private val INLINE_CHOICE_MIN = 560.dp

/** [CardChoiceRow] 的一个选项：名称、一句话说明、可选的小标签（如「试验」）。 */
internal class CardOption(val title: String, val text: String, val tag: String? = null)

/**
 * 组里的一行大选项：名称、一句话，下面几张并排的选项卡片，每张写名称和适合什么情况（文字长、分段放不下时用）。
 * 窄屏时卡片竖着排。
 *
 * 选中的选项有自己的设置时（[detail] 对它返回内容），卡片下面接一块和选中卡片同色的面板，顶上一个小尖角指着选中的卡片，
 * 表明这些设置属于它；换选项时面板淡入淡出、高度跟着平滑变化，展开完把整块面板滚进可见范围（刚打开页面时不滚）。
 */
@Composable
internal fun CardChoiceRow(
    title: String,
    options: List<CardOption>,
    selected: Int,
    description: String? = null,
    note: String? = null,
    summary: String? = null,
    detail: (Int) -> (@Composable ColumnScope.() -> Unit)? = { null },
    onSelect: (Int) -> Unit,
) {
    val compact = LocalCompact.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .groupDivider()
            .rowPadding(compact),
    ) {
        val across = maxWidth >= CARD_CHOICE_ACROSS_MIN
        val gap = Dimens.Space3
        val cardWidth = (maxWidth - gap * (options.size - 1)) / options.size
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space3)) {
            RowTexts(title, summary, description, note, true, null, Modifier)
            Column {
                val cards: @Composable (Modifier) -> Unit = { cardModifier ->
                    options.forEachIndexed { index, option -> OptionCard(option, index == selected, cardModifier) { onSelect(index) } }
                }
                if (across) {
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        cards(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
                        cards(Modifier.fillMaxWidth())
                    }
                }
                // 尖角：并排时指着选中卡片的中间，竖排时靠左。
                val caretTarget = if (across) cardWidth * (selected + 0.5f) + gap * selected else CARET_HALF_WIDTH + Dimens.Space5
                val caretX by animateDpAsState(
                    caretTarget,
                    if (LocalMotionEnabled.current) tween(Motion.STANDARD_MS) else snap(),
                    label = "选项面板尖角",
                )
                // 车主换了选项、新选项有面板时，等面板展开完把它整块滚进来；页面刚打开时的选中项不算。
                val panel = remember { BringIntoViewRequester() }
                var panelSize by remember { mutableStateOf(IntSize.Zero) }
                val margin = with(LocalDensity.current) { DETAIL_SCROLL_MARGIN.toPx() }
                var shownFor by remember { mutableIntStateOf(selected) }
                LaunchedEffect(selected) {
                    if (selected == shownFor) return@LaunchedEffect
                    shownFor = selected
                    if (detail(selected) == null) return@LaunchedEffect
                    delay(DETAIL_SETTLE_MS)
                    panel.bringIntoView(Rect(0f, 0f, panelSize.width.toFloat(), panelSize.height + margin))
                }
                val motion = LocalMotionEnabled.current
                AnimatedContent(
                    targetState = selected,
                    modifier = Modifier
                        .bringIntoViewRequester(panel)
                        .onSizeChanged { panelSize = it },
                    transitionSpec = {
                        if (!motion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0)) using SizeTransform(clip = true)
                        } else {
                            fadeIn(tween(DETAIL_FADE_IN_MS, delayMillis = DETAIL_FADE_OUT_MS)) togetherWith
                                fadeOut(tween(DETAIL_FADE_OUT_MS)) using SizeTransform(clip = true)
                        }
                    },
                    label = "选项面板",
                ) { index ->
                    val content = detail(index)
                    if (content != null) OptionDetail(caretX, content) else Spacer(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private val CARD_CHOICE_ACROSS_MIN = 520.dp
private val CARET_HALF_WIDTH = 9.dp
private val CARET_HEIGHT = 8.dp
private const val DETAIL_FADE_IN_MS = 180
private const val DETAIL_FADE_OUT_MS = 90

/** 面板展开（淡入加高度变化）大致用的时间，过了再滚。 */
private const val DETAIL_SETTLE_MS = 420L

/** 滚动时面板下面多露出的高度。 */
private val DETAIL_SCROLL_MARGIN = 64.dp

/** 选中选项的设置面板：顶上的尖角加一块圆角面板，颜色和选中的卡片一样。 */
@Composable
private fun OptionDetail(caretX: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = Dimens.Space1)) {
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(CARET_HEIGHT)
                .drawBehind {
                    val x = caretX.toPx()
                    val half = CARET_HALF_WIDTH.toPx()
                    val caret = Path().apply {
                        moveTo(x - half, size.height)
                        lineTo(x, 0f)
                        lineTo(x + half, size.height)
                        close()
                    }
                    drawPath(caret, Palette.Tint)
                },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.CardRadius))
                .background(Palette.Tint)
                .hideFirstDivider(),
            content = content,
        )
    }
}

/** 选项面板里的第一行说明：[warn] 时琥珀色、前面一个提醒图标；否则是普通说明的颜色。 */
@Composable
internal fun DetailNote(text: String, warn: Boolean = false) {
    val compact = LocalCompact.current
    Row(
        Modifier
            .fillMaxWidth()
            .groupDivider()
            .rowPadding(compact),
        verticalAlignment = Alignment.Top,
    ) {
        if (warn) {
            Icon(
                Glyphs.Alert,
                contentDescription = null,
                tint = Palette.Warn,
                modifier = Modifier.padding(top = 2.dp, end = Dimens.Space2).size(18.dp),
            )
        }
        Text(
            text,
            style = if (warn) UiType.rowNote(compact) else UiType.rowDesc(compact),
            color = if (warn) Palette.Warn else Palette.Text2,
        )
    }
}

/** 选项卡片：选中的用主色描边 + 淡蓝底，未选中的用分隔线色描边（HIG 的 radio 卡片观感）。 */
@Composable
private fun OptionCard(option: CardOption, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val compact = LocalCompact.current
    val shape = RoundedCornerShape(10.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressedBg = rowPressColor()
    val bg by animateColorAsState(
        when {
            pressed -> pressedBg
            selected -> Palette.Tint
            else -> Color.Transparent
        },
        if (LocalMotionEnabled.current) tween(Motion.FAST_MS) else snap(),
        label = "选项卡片底色",
    )
    Column(
        modifier
            .fillMaxHeight()
            .clip(shape)
            .background(bg)
            .border(if (selected) 2.dp else 1.dp, if (selected) Palette.On else Palette.Divider, shape)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = Dimens.Space3, vertical = if (compact) 10.dp else Dimens.Space3),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
            Text(
                option.title,
                style = UiType.rowTitle(compact),
                color = Palette.Text,
                modifier = Modifier.weight(1f, fill = false),
            )
            option.tag?.let { Tag(it) }
        }
        Text(option.text, style = UiType.rowSummary(compact), color = Palette.Muted, modifier = Modifier.padding(top = 2.dp))
    }
}

/** 灰底小标签（「试验」）：Caption 1，圆角 6，不抢标题的视觉重量。 */
@Composable
internal fun Tag(text: String) {
    Text(
        text,
        style = UiType.caption1,
        color = Palette.Text2,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Palette.Button)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** 组里的一行数值：[名称 / 一句话]  [当前值 ›]，整行可点（点了去改）。数值用次要色，右侧箭头 13pt。 */
@Composable
internal fun ValueRow(
    title: String,
    value: String,
    description: String? = null,
    valueColor: Color = Palette.Muted,
    monospace: Boolean = false,
    note: String? = null,
    summary: String? = null,
    onClick: () -> Unit,
) {
    val compact = LocalCompact.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressedBg = rowPressColor()
    val bg by animateColorAsState(
        if (pressed) pressedBg else Color.Transparent,
        if (LocalMotionEnabled.current) tween(Motion.FAST_MS) else snap(),
        label = "行按压",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .background(bg)
            .groupDivider()
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .rowPadding(compact),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowTexts(title, summary, description, note, true, null, Modifier.weight(1f))
        Text(
            value,
            style = if (monospace) UiType.value(compact) else UiType.option(compact),
            color = valueColor,
            maxLines = 1,
            modifier = Modifier.padding(start = Dimens.Space4),
        )
        Icon(
            Glyphs.Chevron,
            contentDescription = null,
            tint = Palette.Muted,
            modifier = Modifier.padding(start = Dimens.Space1).size(13.dp),
        )
    }
}

/** 组里自由排版的一行（列表、输入框、几个按钮）：和别的行一样的内边距和分隔线。[spacing] 是里面各块之间的距离。 */
@Composable
internal fun GroupRow(modifier: Modifier = Modifier, spacing: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .groupDivider()
            .rowPadding(LocalCompact.current),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** 行里的小标题（名称那一级）。 */
@Composable
internal fun RowTitle(text: String, modifier: Modifier = Modifier, color: Color = Palette.Text) {
    Text(text, style = UiType.rowTitle(LocalCompact.current), color = color, modifier = modifier)
}

/** 行里的说明文字。 */
@Composable
internal fun RowDescription(text: String, modifier: Modifier = Modifier, color: Color = Palette.Muted) {
    Text(text, style = UiType.rowDesc(LocalCompact.current), color = color, modifier = modifier)
}

/** 行里的提示：默认琥珀色加粗（要用户注意的）；[warn] 为 false 时是普通说明的样子。可点时点它去处理。 */
@Composable
internal fun RowNote(text: String, warn: Boolean = true, onClick: (() -> Unit)? = null) {
    val compact = LocalCompact.current
    Text(
        text,
        style = if (warn) UiType.rowNote(compact) else UiType.rowDesc(compact),
        color = if (warn) Palette.Warn else Palette.Muted,
        modifier = Modifier
            .padding(top = 2.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
    )
}

/**
 * 行里的名称和文字：名称下面一句话（[summary]）一直显示；更长的解释（说明、非警告的附注）收进名称后的「?」，点开才显示；
 * 警告和可点的附注照常显示，免得车主漏看要处理的事。
 */
@Composable
private fun RowTexts(
    title: String,
    summary: String?,
    description: String?,
    note: String?,
    noteWarn: Boolean,
    onNoteClick: (() -> Unit)?,
    modifier: Modifier,
) {
    val noteInHelp = note != null && !noteWarn && onNoteClick == null
    val help = listOfNotNull(description, note.takeIf { noteInHelp }).joinToString("\n").ifEmpty { null }
    Column(modifier) {
        RowHeader(title, help, summary = summary)
        if (note != null && !noteInHelp) RowNote(note, noteWarn, onNoteClick)
    }
}

/**
 * 行的名称；有说明时名称后面跟一个「?」：说明平时收起，点「?」在下面展开一块、再点收起（每行各自记）。
 * 「?」自己可点，点它不会触发整行的开关或跳转。[summary] 是名称下面一直显示的一句话。
 */
@Composable
internal fun RowHeader(title: String, help: String?, modifier: Modifier = Modifier, summary: String? = null) {
    var shown by rememberSaveable(help) { mutableStateOf(false) }
    val compact = LocalCompact.current
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowTitle(title, Modifier.weight(1f, fill = false))
            if (help != null) HelpButton(shown) { shown = !shown }
        }
        if (summary != null) {
            Text(summary, style = UiType.rowSummary(compact), color = Palette.Muted, modifier = Modifier.padding(top = 2.dp))
        }
        if (help != null && shown) {
            RowDescription(
                help,
                Modifier
                    .padding(top = Dimens.Space2)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Palette.Button)
                    .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
                color = Palette.Text2,
            )
        }
    }
}

/** 「?」帮助按钮：22pt 圆圈，副标题字号；命中区 44×44（HIG 最小可点尺寸）。 */
@Composable
private fun HelpButton(shown: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.row_help)
    val state = stringResource(if (shown) R.string.row_help_shown else R.string.row_help_hidden)
    Box(
        Modifier
            .padding(start = Dimens.Space1)
            .size(Dimens.RowMinHeight)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = Palette.Accent),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = label
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (shown) Palette.On else Color.Transparent)
                .border(1.5.dp, if (shown) Palette.On else Palette.Accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "?",
                style = UiType.footnote.copy(fontWeight = FontWeight.SemiBold, lineHeight = 13.sp),
                color = if (shown) Palette.OnAccent else Palette.Accent,
                maxLines = 1,
            )
        }
    }
}

/**
 * 滑动开关：51×31pt 的轨道、27pt 白圆点（HIG 开关的实物比例），开是 systemGreen，关是 systemFill。
 * 圆点在轨道里对称留 2pt 边距，切换时圆点位置动画 0.18s；「减弱动态效果」时直接跳到位。
 */
@Composable
private fun PillSwitch(checked: Boolean, enabled: Boolean) {
    val inset = 2.dp
    val track = Dimens.SwitchHeight
    val width = Dimens.SwitchWidth
    val knob = Dimens.SwitchKnob
    val x by animateDpAsState(
        if (checked) width - knob - inset else inset,
        if (LocalMotionEnabled.current) tween(Motion.FAST_MS) else snap(),
        label = "开关圆点",
    )
    val trackColor by animateColorAsState(
        if (checked) Palette.Positive else Palette.SwitchOff,
        if (LocalMotionEnabled.current) tween(Motion.FAST_MS) else snap(),
        label = "开关轨道",
    )
    Box(
        Modifier
            .size(width, track)
            .alpha(if (enabled) 1f else 0.6f)
            .clip(RoundedCornerShape(percent = 50))
            .background(trackColor),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset { IntOffset(x.roundToPx(), 0) }
                .size(knob)
                .shadow(1.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/**
 * 分段选择：HIG segmented control——灰底槽、选中段是浮起来的白色滑块、字用主色深浅两档；
 * 高度 32pt（HIG 的分段控件在 iOS 上就是 32pt 高），圆角 9pt，标签 Subheadline 15pt。
 * [fill] 为真时各段等宽铺满，否则按字宽。
 */
@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier, fill: Boolean) {
    val compact = LocalCompact.current
    val thumb = RoundedCornerShape(7.dp)
    Row(
        modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Palette.SegmentBackground)
            .padding(2.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val on = index == selected
            Box(
                (if (fill) Modifier.weight(1f) else Modifier.widthIn(min = if (compact) 56.dp else 64.dp))
                    .heightIn(min = 28.dp)
                    .then(if (on) Modifier.shadow(if (Palette.dark) 0.dp else 2.dp, thumb, clip = false) else Modifier)
                    .clip(thumb)
                    .background(if (on) Palette.SegmentThumb else Color.Transparent)
                    .selectable(
                        selected = on,
                        role = Role.RadioButton,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = Palette.Accent),
                    ) { onSelect(index) }
                    .padding(horizontal = Dimens.Space2),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = UiType.subheadline.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (on) Palette.SegmentThumbText else Palette.Text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 行的内边距：左右 16pt，上下按 44pt 命中区补齐（矮屏 10、常态 12）。 */
private fun Modifier.rowPadding(compact: Boolean) =
    heightIn(min = if (compact) Dimens.RowMinHeight else Dimens.RowMinHeightWide)
        .padding(horizontal = Dimens.RowSide, vertical = if (compact) 10.dp else Dimens.Space3)

/** 列表行按下时的底色（HIG 列表行的灰闪，深色下压白、浅色下压黑）。 */
@Composable
private fun rowPressColor(): Color =
    if (Palette.dark) Color(0x14FFFFFF) else Color(0x0F000000)

/** 在这一行顶上画分隔线（左侧缩进、1 像素）。 */
internal fun Modifier.groupDivider(): Modifier = drawBehind {
    val inset = DIVIDER_INSET.toPx()
    drawRect(Palette.Divider, topLeft = Offset(inset, 0f), size = Size((size.width - inset).coerceAtLeast(0f), 1f))
}

/** 分组框把内容往上挪 1 像素、高度少报 1 像素，加上圆角裁剪，第一行顶上那条分隔线就看不见了。 */
private fun Modifier.hideFirstDivider(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height - 1).coerceAtLeast(0)) { placeable.place(0, -1) }
}

private val DIVIDER_INSET = Dimens.RowSide
