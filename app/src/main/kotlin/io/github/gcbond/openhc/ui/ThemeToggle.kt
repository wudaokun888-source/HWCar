package io.github.gcbond.openhc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.gcbond.openhc.R
import io.github.gcbond.openhc.settings.AppSettings
import io.github.gcbond.openhc.settings.ThemeMode

/**
 * 页面顶上正中的明暗切换：自动（跟车机系统走，默认）、浅色、深色。
 * 控件按 HIG segmented control 做：灰底槽、整体 32pt 高、选中段是浮起来的滑块（segmented-controls.md › Best practices），
 * 图标段也带无障碍描述，读屏能念出「浅色 / 深色」。
 */
@Composable
internal fun ThemeToggle(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings = remember(context) { AppSettings(context) }
    var mode by remember { mutableStateOf(settings.themeMode) }
    val systemDark = isSystemInDarkTheme()
    val pick = { next: String ->
        mode = next
        settings.themeMode = next
        Palette.dark = ThemeMode.isDark(next, systemDark)
    }
    Row(
        modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Palette.SegmentBackground)
            .padding(2.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ThemeChoice(
            label = stringResource(R.string.theme_auto),
            description = stringResource(R.string.theme_auto),
            selected = mode == ThemeMode.AUTO,
            onClick = { pick(ThemeMode.AUTO) },
        )
        ThemeChoice(
            glyph = Glyphs.Sun,
            label = stringResource(R.string.theme_light),
            description = stringResource(R.string.theme_light),
            selected = mode == ThemeMode.LIGHT,
            selectedTint = Palette.Sun,
            onClick = { pick(ThemeMode.LIGHT) },
        )
        ThemeChoice(
            glyph = Glyphs.Moon,
            label = stringResource(R.string.theme_dark),
            description = stringResource(R.string.theme_dark),
            selected = mode == ThemeMode.DARK,
            selectedTint = Palette.Moon,
            onClick = { pick(ThemeMode.DARK) },
        )
    }
}

/**
 * 一段：选中时滑块底、字变实（滑块与字色由 [Palette.SegmentThumb] / [Palette.SegmentThumbText] 给），
 * 未选中时次要色。28pt 的高度加底槽 2pt，整体 32pt，与 HIG 的分段控件一致。
 */
@Composable
private fun ThemeChoice(
    label: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    glyph: ImageVector? = null,
    selectedTint: Color = Palette.Text,
) {
    Box(
        Modifier
            .heightIn(min = 28.dp)
            .widthIn(min = if (glyph != null) 40.dp else 56.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) Palette.SegmentThumb else Color.Transparent)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = Palette.Accent),
            ) { onClick() }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (selected) selectedTint else Palette.Text2
        if (glyph != null) {
            Icon(glyph, contentDescription = description, tint = tint, modifier = Modifier.size(17.dp))
        } else {
            Text(
                label,
                style = UiType.footnote.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                color = tint,
                maxLines = 1,
            )
        }
    }
}
