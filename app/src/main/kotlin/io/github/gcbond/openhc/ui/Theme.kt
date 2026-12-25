package io.github.gcbond.openhc.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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

// HWCar 的视觉：黑白灰底 + 一块通透的白卡片，主色只留给真正要点的东西（iOS 设置 / 支持 App 那一套）。
// 深色、浅色两套，页面顶上的太阳月亮切换（见 [ThemeToggle]），默认深色。

/**
 * 配色。各颜色按 [dark] 取深色或浅色那一套；[dark] 是快照状态，切换后读过它的界面都会重画，
 * 所以只能在组合、布局、绘制时读，不要存进 remember 或顶层常量。
 */
internal object Palette {
    /** 当前是不是深色。由 [MainActivity][io.github.gcbond.openhc.MainActivity] 按设置写入，[ThemeToggle] 切换。 */
    var dark by mutableStateOf(true)

    private fun pick(dark: Long, light: Long) = Color(if (this.dark) dark else light)

    /** 页面底色。 */
    val Background get() = pick(0xFF000000, 0xFFF2F2F7)

    /** 卡片、分组框。 */
    val Card get() = pick(0xFF1C1C1E, 0xFFFFFFFF)

    /** 卡片描边：iOS 的卡片靠底色分层，不画线。留空给个别需要描边的地方用。 */
    val CardBorder get() = pick(0x00000000, 0x00000000)

    /** 需要一圈细线的容器（比如空状态、二维码外框）。 */
    val Hairline get() = pick(0xFF2C2C2E, 0xFFE5E5EA)

    val Text get() = pick(0xFFF2F2F7, 0xFF0B0B0F)

    /** 比正文淡一档、仍要读的文字（卡片里的一句话说明）。 */
    val Text2 get() = pick(0xFFD6D6DC, 0xFF3C3C43)

    /** 次要文字：说明、页脚。 */
    val Muted get() = pick(0xFF8E8E93, 0xFF8A8A8E)

    /** 主色：链接、图标、开关打开、主按钮。 */
    val Accent get() = pick(0xFF0A84FF, 0xFF007AFF)

    /** 图标底下的浅色方块。 */
    val Tint get() = if (dark) Color(0x2E0A84FF) else Color(0x14007AFF)

    /** 要用户注意的：缺东西、出错、需要重开才生效。 */
    val Warn get() = pick(0xFFFF9F0A, 0xFFB25E00)
    val WarnBackground get() = if (dark) Color(0xFF2A2113) else Color(0xFFFFF6E8)
    val WarnBorder get() = if (dark) Color(0x00000000) else Color(0x00000000)

    /** 好的状态（开着、已连上）的小圆点。 */
    val Positive get() = pick(0xFF30D158, 0xFF34C759)

    /** 「支持一下作者」的爱心：淡红，不抢主按钮的眼。 */
    val Heart get() = pick(0xFFFF6B81, 0xFFE5484D)

    /** 主按钮、开关打开、选项选中。上面的字用 [OnAccent]。 */
    val On get() = pick(0xFF0A84FF, 0xFF007AFF)
    val OnAccent get() = Color.White
    val SwitchOff get() = pick(0xFF39393D, 0xFFE9E9EB)

    /** 次要按钮（「设置」「返回」「停止」、行内小按钮）的底色和字色。 */
    val Button get() = pick(0xFF2C2C2E, 0xFFFFFFFF)
    val ButtonText get() = pick(0xFFF2F2F7, 0xFF0B0B0F)

    /** 分段选择、声道一排的底槽，和选中那一段的滑块。 */
    val SegmentBackground get() = pick(0x3D767680, 0x1F767680)
    val SegmentThumb get() = pick(0xFF636366, 0xFFFFFFFF)
    val SegmentThumbText get() = pick(0xFFF2F2F7, 0xFF0B0B0F)

    val Divider get() = pick(0xFF38383A, 0xFFE5E5EA)

    /** 连接码方框。 */
    val PinBox get() = pick(0xFF2C2C2E, 0xFFEFEFF4)
    val PinText get() = pick(0xFFF2F2F7, 0xFF0B0B0F)

    /** 弹出框的底色。 */
    val Raised get() = pick(0xFF1C1C1E, 0xFFFFFFFF)

    /** 设置页左边目录里选中的那一项。 */
    val NavSelected get() = pick(0x330A84FF, 0x14007AFF)
    val NavSelectedText get() = pick(0xFF0A84FF, 0xFF007AFF)

    /** 太阳、月亮选中时的颜色。 */
    val Sun get() = Color(0xFFF5A623)
    val Moon get() = pick(0xFFF2F2F7, 0xFF3C3C43)

    /** 应用标记、大图标的渐变（和桌面图标同一套：深青 → 亮蓝）。 */
    val BrandGradient get() = listOf(Color(0xFF1FB6C1), Color(0xFF2F6BFF))
}

/** 公共尺寸。 */
internal object Dimens {
    /** 页面左右留白；窄屏（宽不到 [WIDE_PAGE_MIN]）收成 [PageSideNarrow]。 */
    val PageSide = 28.dp
    val PageSideNarrow = 18.dp
    val WIDE_PAGE_MIN = 600.dp

    /** 低于这个高度算矮屏：字号、间距收一档。 */
    val CompactHeight = 560.dp
    val CardRadius = 20.dp
    val CardPadding = 22.dp
    val CardPaddingCompact = 16.dp
}

/** 当前是不是矮屏（见 [Dimens.CompactHeight]），由各页面的根布局按实际高度提供。 */
internal val LocalCompact = compositionLocalOf { false }

/** 各处文字样式。只定字号、粗细，颜色由调用处给。中文不加字距，拉丁字母略收紧（和 iOS 一致）。 */
internal object UiType {
    private val base = TextStyle(letterSpacing = 0.sp)

    fun title(compact: Boolean) = base.copy(
        fontSize = if (compact) 22.sp else 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    )
    val topButton = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium)
    val pill = base.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    fun action(compact: Boolean) = base.copy(fontSize = if (compact) 14.sp else 15.sp, fontWeight = FontWeight.Medium)

    // 首页卡片
    fun cardTitle(compact: Boolean) = base.copy(
        fontSize = if (compact) 21.sp else 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    )
    fun cardText(compact: Boolean) = base.copy(fontSize = if (compact) 14.sp else 16.sp, lineHeight = 1.5.em)
    fun cardHeader(compact: Boolean) = base.copy(fontSize = if (compact) 12.sp else 13.sp, fontWeight = FontWeight.Medium)
    val status = base.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    val hint = base.copy(fontSize = 13.sp, lineHeight = 1.45.em)
    fun message(compact: Boolean) = base.copy(fontSize = if (compact) 16.sp else 18.sp, lineHeight = 1.45.em)
    fun footer(compact: Boolean) = base.copy(fontSize = if (compact) 11.sp else 12.sp, lineHeight = 1.4.em)

    // 设置页
    fun groupTitle(compact: Boolean) = base.copy(
        fontSize = if (compact) 12.sp else 13.sp,
        fontWeight = FontWeight.Medium,
    )
    fun nav(compact: Boolean) = base.copy(fontSize = if (compact) 15.sp else 16.sp)
    fun rowTitle(compact: Boolean) = base.copy(fontSize = if (compact) 15.sp else 17.sp)
    fun rowSummary(compact: Boolean) = base.copy(fontSize = if (compact) 12.sp else 13.sp, lineHeight = 1.4.em)
    fun rowDesc(compact: Boolean) = base.copy(fontSize = if (compact) 12.sp else 13.sp, lineHeight = 1.45.em)
    fun rowNote(compact: Boolean) =
        base.copy(fontSize = if (compact) 12.sp else 13.sp, fontWeight = FontWeight.Medium, lineHeight = 1.4.em)
    fun option(compact: Boolean) = base.copy(fontSize = if (compact) 13.sp else 14.sp)
    fun value(compact: Boolean) = base.copy(fontSize = if (compact) 13.sp else 14.sp, fontFamily = FontFamily.Monospace)
    fun chevron(compact: Boolean) = base.copy(fontSize = if (compact) 18.sp else 20.sp)
}

/**
 * 全应用的主题：按 [Palette.dark] 用深色或浅色。还在用的 Material 组件（输入框、弹框）从这里取色：
 * 主色是系统蓝，「错误」用提醒色，和自己画的控件一致。顺带把状态栏图标的黑白跟着换。
 */
@Composable
internal fun OpenHcTheme(content: @Composable () -> Unit) {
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
            surfaceContainerLowest = Palette.Card,
            surfaceContainerLow = Palette.Card,
            surfaceContainer = Palette.Card,
            surfaceContainerHigh = Palette.Raised,
            surfaceContainerHighest = Palette.Button,
            outline = Palette.Muted,
            outlineVariant = Palette.SwitchOff,
            error = Palette.Warn,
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
            surfaceContainerLowest = Palette.Card,
            surfaceContainerLow = Palette.Card,
            surfaceContainer = Palette.Card,
            surfaceContainerHigh = Palette.Raised,
            surfaceContainerHighest = Palette.Button,
            outline = Palette.Muted,
            outlineVariant = Palette.SwitchOff,
            error = Palette.Warn,
            onError = Color.White,
            errorContainer = Palette.WarnBackground,
            onErrorContainer = Palette.Warn,
        )
    }
    // 中文不加字距；其余沿用默认字号。
    val d = Typography()
    val typography = Typography(
        bodyLarge = d.bodyLarge.copy(letterSpacing = 0.sp),
        bodyMedium = d.bodyMedium.copy(letterSpacing = 0.sp),
        bodySmall = d.bodySmall.copy(letterSpacing = 0.sp),
        labelLarge = d.labelLarge.copy(letterSpacing = 0.sp),
        labelMedium = d.labelMedium.copy(letterSpacing = 0.sp),
        labelSmall = d.labelSmall.copy(letterSpacing = 0.sp),
        titleMedium = d.titleMedium.copy(letterSpacing = 0.sp),
        titleSmall = d.titleSmall.copy(letterSpacing = 0.sp),
    )
    val view = LocalView.current
    SideEffect {
        val activity = view.context.findActivity() ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = !Palette.dark
        controller.isAppearanceLightNavigationBars = !Palette.dark
    }
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
