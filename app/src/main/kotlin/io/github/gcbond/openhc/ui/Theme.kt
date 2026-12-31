package io.github.gcbond.openhc.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

// 视觉系统。取值全部来自 Apple Human Interface Guidelines（github.com/dickwu/apple-design-skill，
// references/hig/color.md › Specifications、references/hig/typography.md › iOS, iPadOS Dynamic Type sizes、
// references/hig/layout.md › Visual hierarchy），本文件是这些条款在本工程里的唯一落地点：
//
// - 颜色只用 HIG 的「语义色」：label / secondaryLabel / tertiaryLabel、systemBackground 三级、
//   separator、systemBlue / green / orange / red / pink，深浅两套各自成套，另有「提高对比度」变体
//   （color.md › Best practices：Make sure all your app's colors work well in light, dark, and increased contrast contexts）。
// - 字号只用 HIG 的文本样式（Large Title … Caption 2），单位 sp，跟随系统字体大小（Dynamic Type）；
//   最小 11pt，中文不加字距，拉丁字母按 HIG tracking 收紧（typography.md › Ensuring legibility）。
// - 间距落在 4pt 栅格上，行高不小于 44pt，控件命中区不小于 44×44pt（accessibility.md › Mobility）。
// - 圆角统一走 continuous 观感的 12/16/26，阴影只给浮层，内容卡片靠底色分层（materials.md › Standard materials）。

/**
 * 配色。各颜色按 [dark] 取深色或浅色那一套；[dark] 是快照状态，切换后读过它的界面都会重画，
 * 所以只能在组合、布局、绘制时读，不要存进 remember 或顶层常量。
 *
 * 命名对照 HIG：Text=label，Text2=secondaryLabel，Muted=tertiaryLabel，Card=secondarySystemGroupedBackground，
 * Background=systemGroupedBackground，Divider=separator，Accent=systemBlue，Positive=systemGreen，Warn=systemOrange。
 */
/** 系统设置里的「高对比度文字」开关（Settings > Accessibility > Display & Text Size）。 */
private const val HIGH_TEXT_CONTRAST = "high_text_contrast_enabled"

internal object Palette {
    /** 当前是不是深色。由 [MainActivity][io.github.gcbond.openhc.MainActivity] 按设置写入，[ThemeToggle] 切换。 */
    var dark by mutableStateOf(true)

    /** 系统「提高对比度」是否打开（无障碍设置）。打开时文字更实、分隔线更深。 */
    var increasedContrast by mutableStateOf(false)

    private fun pick(dark: Color, light: Color) = if (this.dark) dark else light

    // ---------------------------------------------------------------- 背景（HIG 三级背景色）

    /** 页面底色：浅色是分组背景 #F2F2F7，深色是纯黑 #000000（color.md › iOS system gray colors）。 */
    val Background get() = pick(Color(0xFF000000), Color(0xFFF2F2F7))

    /** 分组框、卡片：浅色纯白，深色 #1C1C1E（secondarySystemGroupedBackground）。 */
    val Card get() = pick(Color(0xFF1C1C1E), Color(0xFFFFFFFF))

    /** 卡片描边。HIG 的分组靠底色分层，不画线，留空。 */
    val CardBorder get() = Color(0x00000000)

    /** 需要一圈细线的容器（空状态、二维码外框）：separator。 */
    val Hairline get() = pick(Color(0xFF38383A), Color(0xFFC6C6C8))

    /** 浮层（弹窗、弹出页）：三级背景。 */
    val Raised get() = pick(Color(0xFF1C1C1E), Color(0xFFFFFFFF))

    // ---------------------------------------------------------------- 文字（HIG label 三级）

    /** 正文：label。 */
    val Text get() = pick(Color(0xFFFFFFFF), Color(0xFF000000))

    /**
     * 次要正文：secondaryLabel。HIG 原值是 60% 不透明，但浅色下压在白底上只有 3.44:1，
     * 不满足「17pt 以下文字 4.5:1」（accessibility.md › Vision）。浅色取 78%（白底 5.8:1、分组底 5.3:1），
     * 深色 HIG 原值 60% 在 #1C1C1E 上已有 5.95:1，照用。
     */
    val Text2 get() = if (dark) {
        Color(0x99EBEBF5)
    } else {
        Color(0xFF3C3C43).copy(alpha = if (increasedContrast) 0.9f else 0.78f)
    }

    /** 说明、页脚：tertiaryLabel。浅色取 74%（分组底 4.7:1、白底 4.9:1），提高对比度时再抬到 0.9。 */
    val Muted get() = if (dark) {
        Color(0x8CEBEBF5)
    } else {
        Color(0xFF3C3C43).copy(alpha = if (increasedContrast) 0.9f else 0.74f)
    }

    // ---------------------------------------------------------------- 强调色与状态色

    /** systemBlue：链接、图标、开关打开、主按钮。 */
    val Accent get() = pick(Color(0xFF0091FF), Color(0xFF0088FF))

    /** 主色底（按钮、选中）：与 [Accent] 同色，字用白色。 */
    val On get() = pick(Color(0xFF0091FF), Color(0xFF0088FF))
    val OnAccent get() = Color.White

    /** 淡蓝底：图标底块、选中行背景（systemBlue 12%~20%）。 */
    val Tint get() = if (dark) Color(0x290091FF) else Color(0x1A0088FF)

    /**
     * 需要车主注意的：systemOrange。浅色下文字用深一档的橙色，压在提示底色 #FFF4E5 上有 4.96:1；
     * HIG 原值 #FF9500 在这个底色上只有 2.2:1（color.md › Best practices：increased contrast）。
     */
    val Warn get() = pick(Color(0xFFFF9230), Color(0xFFB34A00))
    val WarnBackground get() = if (dark) Color(0xFF2A2113) else Color(0xFFFFF4E5)
    val WarnBorder get() = Color(0x00000000)

    /** 正常、已连接：systemGreen。 */
    val Positive get() = pick(Color(0xFF30D158), Color(0xFF34C759))

    /** 危险、断开：systemRed（文字用加深一档，保证对比度）。 */
    val Danger get() = pick(Color(0xFFFF6165), Color(0xFFD70015))

    /**
     * 「支持一下作者」的爱心：systemPink，克制使用。它是 13pt 的文字按钮，浅色下用加深一档的
     * #D70045（白底 5.28:1、分组底 4.73:1），HIG 原值 #FF2D55 只有 3.65:1。
     */
    val Heart get() = pick(Color(0xFFFF375F), Color(0xFFD70045))

    // ---------------------------------------------------------------- 控件

    /** 次要按钮、灰底标签：tertiarySystemFill。 */
    val Button get() = if (dark) Color(0x3D787880) else Color(0x1F787880)
    val ButtonText get() = Text

    /** 开关关闭时的轨道：systemFill。 */
    val SwitchOff get() = if (dark) Color(0xFF39393D) else Color(0xFFE9E9EB)

    /** 分段控件的底槽与滑块（HIG segmented controls：底槽 systemFill，滑块白/深灰）。 */
    val SegmentBackground get() = if (dark) Color(0x3D767680) else Color(0x1F767680)
    val SegmentThumb get() = pick(Color(0xFF636366), Color(0xFFFFFFFF))
    val SegmentThumbText get() = pick(Color(0xFFFFFFFF), Color(0xFF000000))

    /** 分隔线（列表行与行之间）：separator。 */
    val Divider get() = pick(Color(0xFF38383A), Color(0xFFC6C6C8))

    /** 连接码方框。 */
    val PinBox get() = if (dark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    val PinText get() = Text

    /** 设置页左边目录里选中的那一项：systemBlue 12% 底 + 蓝色字。 */
    val NavSelected get() = Tint
    val NavSelectedText get() = Accent

    /** 太阳、月亮选中时的颜色。 */
    val Sun get() = Color(0xFFF5A623)
    val Moon get() = pick(Color(0xFFF2F2F7), Color(0xFF3C3C43))

    /** 应用标记、大图标的渐变（和桌面图标同一套：深青 → 亮蓝）。 */
    val BrandGradient get() = listOf(Color(0xFF1FB6C1), Color(0xFF2F6BFF))
}

/**
 * 公共尺寸。全部是 4pt 栅格的整数倍（layout.md › Visual hierarchy：用负空间分组），
 * 行高与命中区不小于 44pt（accessibility.md › Mobility › Table）。
 */
internal object Dimens {
    /** 页面左右留白；窄屏（宽不到 [WIDE_PAGE_MIN]）收成 [PageSideNarrow]。 */
    val PageSide = 20.dp
    val PageSideNarrow = 16.dp
    val WIDE_PAGE_MIN = 600.dp

    /** 低于这个高度算矮屏：字号、间距收一档，但字号不低于 11pt。 */
    val CompactHeight = 560.dp

    /** 分组框圆角（HIG inset grouped 观感：12）。 */
    val CardRadius = 12.dp
    val CardPadding = 20.dp
    val CardPaddingCompact = 16.dp

    /** 浮层（弹窗、选项面板）圆角。 */
    val SheetRadius = 16.dp
    val DialogRadius = 14.dp

    /** 一行列表的最小高度：44pt 命中区，车机上加到 52pt。 */
    val RowMinHeight = 44.dp
    val RowMinHeightWide = 52.dp

    /** 列表行左右内边距。 */
    val RowSide = 16.dp

    /** 导航栏高度（HIG：44pt）。 */
    val NavBarHeight = 44.dp

    /** 主按钮高度（HIG 大号 filled 按钮 50pt）。 */
    val ButtonHeight = 50.dp

    /** 开关尺寸（HIG 开关 51×31pt，圆点 27pt）。 */
    val SwitchWidth = 51.dp
    val SwitchHeight = 31.dp
    val SwitchKnob = 27.dp

    /** 图标底块（设置行左侧的圆角小方块）。 */
    val IconTile = 29.dp

    // ---- 间距级数（4pt 栅格）
    val Space1 = 4.dp
    val Space2 = 8.dp
    val Space3 = 12.dp
    val Space4 = 16.dp
    val Space5 = 20.dp
    val Space6 = 24.dp
    val Space8 = 32.dp
}

/** 动效时长与曲线。HIG（motion.md › Providing feedback）要求动效服务于理解、可被「减弱动态效果」关掉。 */
internal object Motion {
    /** 状态切换（开关、选中）：短、克制。 */
    const val FAST_MS = 180

    /** 常规进出场：HIG 常用 0.25s 上下。 */
    const val STANDARD_MS = 250

    /** 整块内容替换（换页、换面板）：不超过 0.35s。 */
    const val EMPHASIZED_MS = 350
}

/** 系统是否允许动画（「减弱动态效果」/开发者选项里的动画倍率为 0 时不算）。 */
internal val LocalMotionEnabled = compositionLocalOf { true }

/** 当前是不是矮屏（见 [Dimens.CompactHeight]），由各页面的根布局按实际高度提供。 */
internal val LocalCompact = compositionLocalOf { false }

/**
 * 文本样式。只定字号、字重、行高，颜色由调用处给。
 *
 * 全部取自 HIG 的 iOS Large（默认档）文本样式，单位 sp 跟随系统字体大小：
 * Large Title 34/41 Bold · Title 1 28/34 Bold · Title 2 22/28 Bold · Title 3 20/25 Semibold ·
 * Headline 17/22 Semibold · Body 17/22 · Callout 16/21 · Subheadline 15/20 · Footnote 13/18 ·
 * Caption 1 12/16 · Caption 2 11/13（typography.md › iOS, iPadOS Dynamic Type sizes › Large）。
 * 车机矮屏用 (compact) 那一档，整体降到下一级文本样式，而不是随手写小字号。
 */
internal object UiType {
    private fun style(size: Float, line: Float, weight: FontWeight = FontWeight.Normal, tracking: Float = 0f) =
        TextStyle(
            fontSize = size.sp,
            lineHeight = line.sp,
            fontWeight = weight,
            letterSpacing = tracking.sp,
            fontFamily = FontFamily.Default,
        )

    // HIG 文本样式
    val largeTitle = style(34f, 41f, FontWeight.Bold, -0.4f)
    val title1 = style(28f, 34f, FontWeight.Bold, -0.4f)
    val title2 = style(22f, 28f, FontWeight.Bold, -0.2f)
    val title3 = style(20f, 25f, FontWeight.SemiBold)
    val headline = style(17f, 22f, FontWeight.SemiBold)
    val body = style(17f, 22f)
    val callout = style(16f, 21f)
    val subheadline = style(15f, 20f)
    val footnote = style(13f, 18f)
    val caption1 = style(12f, 16f)
    val caption2 = style(11f, 13f)

    /** 数字与连接码用的等宽体，仍按 Subheadline 的字号。 */
    val monospacedValue = subheadline.copy(fontFamily = FontFamily.Monospace)

    // ---- 语义别名（页面按用途取用，不直接挑字号）

    /** 页面大标题（首页应用名、设置页标题）。 */
    fun title(compact: Boolean) = if (compact) title1 else largeTitle

    /** 导航栏上的文字按钮（「设置」「返回」），17pt Medium、命中区靠容器给足 44。 */
    val navAction = body.copy(fontWeight = FontWeight.Medium)
    val topButton get() = navAction

    /** 主按钮文案（17pt Semibold）。 */
    val pill = headline
    val action = headline.copy(fontSize = 17.sp, lineHeight = 22.sp)

    // ---- 首页卡片
    fun cardTitle(compact: Boolean) = if (compact) title3 else title2
    fun cardText(compact: Boolean) = if (compact) subheadline else body
    fun cardHeader(compact: Boolean) = footnote.copy(fontWeight = FontWeight.Medium)
    val status = headline
    val hint = footnote
    fun message(compact: Boolean) = if (compact) callout else body
    fun footer(compact: Boolean) = footnote

    // ---- 设置页
    /** 分组标题：Footnote 13，全大写英文按 HIG 建议用 13pt；中文保持原样。 */
    fun groupTitle(compact: Boolean) = footnote.copy(fontWeight = FontWeight.Medium)
    /** 设置页左侧目录。 */
    fun nav(compact: Boolean) = body
    /** 行标题：Body 17；车机矮屏降至 Callout 16。 */
    fun rowTitle(compact: Boolean) = if (compact) callout else body
    /** 行副标题（名称下一句话）：Footnote 13。 */
    fun rowSummary(compact: Boolean) = footnote
    /** 行说明：Footnote 13。 */
    fun rowDesc(compact: Boolean) = footnote
    /** 行内提示：Footnote 13 Semibold，提示要显眼但不抢标题。 */
    fun rowNote(compact: Boolean) = footnote.copy(fontWeight = FontWeight.SemiBold)
    /** 分段选项、右侧数值：Subheadline 15。 */
    fun option(compact: Boolean) = subheadline
    fun value(compact: Boolean) = subheadline.copy(fontFamily = FontFamily.Monospace)
    fun chevron(compact: Boolean) = subheadline
}

/**
 * 全应用的主题：按 [Palette.dark] 用深色或浅色。还在用的 Material 组件（输入框、弹框）从这里取色：
 * 主色是系统蓝，「错误」用提醒色，和自己画的控件一致。顺带把状态栏图标的黑白跟着换。
 */
@Composable
internal fun OpenHcTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    // 系统「提高对比度」：在组合期读一次，Activity 因配置变化重建时会重新读。
    val highContrast = remember(view) {
        runCatching {
            Settings.Secure.getInt(view.context.contentResolver, HIGH_TEXT_CONTRAST, 0) == 1
        }.getOrDefault(false)
    }
    SideEffect { Palette.increasedContrast = highContrast }
    // 「减弱动态效果」/ 动画倍率为 0 时不做位移动画（motion.md › Best practices：Make motion optional）。
    val motion = remember(view) {
        Settings.Global.getFloat(view.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }

    val colors = if (Palette.dark) {
        darkColorScheme(
            primary = Palette.On,
            onPrimary = Palette.OnAccent,
            primaryContainer = Palette.Tint,
            onPrimaryContainer = Palette.Accent,
            secondary = Palette.Accent,
            onSecondary = Color.White,
            tertiary = Palette.Accent,
            background = Palette.Background,
            onBackground = Palette.Text,
            surface = Palette.Card,
            onSurface = Palette.Text,
            surfaceVariant = Palette.Button,
            onSurfaceVariant = Palette.Muted,
            surfaceContainerLowest = Palette.Background,
            surfaceContainerLow = Palette.Card,
            surfaceContainer = Palette.Card,
            surfaceContainerHigh = Palette.Raised,
            surfaceContainerHighest = Palette.Button,
            outline = Palette.Muted,
            outlineVariant = Palette.Divider,
            error = Palette.Danger,
            onError = Color.White,
            errorContainer = Palette.WarnBackground,
            onErrorContainer = Palette.Warn,
        )
    } else {
        lightColorScheme(
            primary = Palette.On,
            onPrimary = Palette.OnAccent,
            primaryContainer = Palette.Tint,
            onPrimaryContainer = Palette.Accent,
            secondary = Palette.Accent,
            onSecondary = Color.White,
            tertiary = Palette.Accent,
            background = Palette.Background,
            onBackground = Palette.Text,
            surface = Palette.Card,
            onSurface = Palette.Text,
            surfaceVariant = Palette.Button,
            onSurfaceVariant = Palette.Muted,
            surfaceContainerLowest = Palette.Background,
            surfaceContainerLow = Palette.Card,
            surfaceContainer = Palette.Card,
            surfaceContainerHigh = Palette.Raised,
            surfaceContainerHighest = Palette.Button,
            outline = Palette.Muted,
            outlineVariant = Palette.Divider,
            error = Palette.Danger,
            onError = Color.White,
            errorContainer = Palette.WarnBackground,
            onErrorContainer = Palette.Warn,
        )
    }
    // Material 的默认字距是给拉丁字母的；中文不加字距。
    val d = Typography()
    val typography = Typography(
        bodyLarge = UiType.body,
        bodyMedium = UiType.subheadline,
        bodySmall = UiType.footnote,
        labelLarge = UiType.headline,
        labelMedium = UiType.subheadline,
        labelSmall = UiType.caption1,
        titleLarge = UiType.title3,
        titleMedium = UiType.headline,
        titleSmall = UiType.subheadline,
        headlineSmall = UiType.title3,
        headlineMedium = UiType.title2,
        displaySmall = UiType.title1,
        displayMedium = UiType.title1,
        displayLarge = UiType.largeTitle,
    )
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(Dimens.CardRadius),
        large = RoundedCornerShape(Dimens.SheetRadius),
        extraLarge = RoundedCornerShape(26.dp),
    )
    SideEffect {
        val activity = view.context.findActivity() ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = !Palette.dark
        controller.isAppearanceLightNavigationBars = !Palette.dark
    }
    CompositionLocalProvider(LocalMotionEnabled provides motion) {
        MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
    }
}

internal fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
