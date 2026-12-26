package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.Palette
import it.federicoraponi.yatzo.designsystem.paletteColors
import it.federicoraponi.yatzo.designsystem.supportsDynamicColor

private const val COLUMNS = 3

/** The themes, each one with its own colors. */
@Composable
internal fun PalettePicker(selected: Palette, premium: Boolean, onSelect: (Palette) -> Unit) {
    val palettes = Palette.entries.filter {
        when (it) {
            Palette.Wallpaper -> supportsDynamicColor
            Palette.Gold -> premium
            else -> true
        }
    }
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
        for (row in palettes.chunked(COLUMNS)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                for (palette in row) {
                    PaletteItem(palette, palette == selected, Modifier.weight(1f)) { onSelect(palette) }
                }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PaletteItem(palette: Palette, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val theme = MaterialTheme.colorScheme
    val colors = paletteColors(palette, dark = theme.surface.luminance() < 0.5f)
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .border(3.dp, if (selected) theme.primary else Color.Transparent, CircleShape)
                .padding(6.dp)
                .size(52.dp)
                .clip(CircleShape),
        ) {
            Row {
                Box(Modifier.weight(1f).fillMaxHeight().background(colors.primary))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.weight(1f).fillMaxWidth().background(colors.primaryContainer))
                    Box(Modifier.weight(1f).fillMaxWidth().background(colors.tertiary))
                }
            }
        }
        Text(
            LocalStrings.current.name(palette),
            color = if (selected) theme.primary else theme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
