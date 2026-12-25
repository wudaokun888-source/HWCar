package io.github.gcbond.openhc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.gcbond.openhc.R
import io.github.gcbond.openhc.settings.AppSettings
import io.github.gcbond.openhc.settings.ThemeMode

/**
 * 页面顶上正中的明暗切换：自动（跟车机系统走，默认）、浅色、深色。
 * 自动档在系统切夜间模式时由 MainActivity 的 FollowSystemTheme 跟着换，这里只负责记选择。
 */
@Composable
internal fun ThemeToggle(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings = remember(context) { AppSettings(context) }
    val compact = LocalCompact.current
    var mode by remember { mutableStateOf(settings.themeMode) }
    val systemDark = isSystemInDarkTheme()
    val pick = { next: String ->
        mode = next
        settings.themeMode = next
        Palette.dark = ThemeMode.isDark(next, systemDark)
    }
    Row(
        modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(Palette.SegmentBackground)
            .padding(2.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ThemeChoice(
            label = stringResource(R.string.theme_auto),
            selected = mode == ThemeMode.AUTO,
            compact = compact,
            widthDp = 64,
            onClick = { pick(ThemeMode.AUTO) },
        )
        ThemeChoice(
            glyph = Glyphs.Sun,
            label = stringResource(R.string.theme_light),
            selected = mode == ThemeMode.LIGHT,
            selectedTint = Palette.Sun,
            compact = compact,
            onClick = { pick(ThemeMode.LIGHT) },
        )
        ThemeChoice(
            glyph = Glyphs.Moon,
            label = stringResource(R.string.theme_dark),
            selected = mode == ThemeMode.DARK,
            selectedTint = Palette.Moon,
            compact = compact,
            onClick = { pick(ThemeMode.DARK) },
        )
    }
}

@Composable
private fun ThemeChoice(
    label: String,
    selected: Boolean,
    compact: Boolean,
    glyph: ImageVector? = null,
    selectedTint: Color = Palette.Text,
    widthDp: Int? = null,
    onClick: () -> Unit,
) {
    val height = if (compact) 34.dp else 38.dp
    val width = widthDp?.dp ?: (if (compact) 46.dp else 52.dp)
    Box(
        Modifier
            .size(width, height)
            .clip(RoundedCornerShape(percent = 50))
            .background(if (selected) Palette.SegmentThumb else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (selected) selectedTint else Palette.Muted
        if (glyph != null) {
            Icon(glyph, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        } else {
            Text(
                label,
                style = UiType.hint.copy(fontSize = if (compact) 12.sp else 13.sp),
                color = tint,
            )
        }
    }
}
