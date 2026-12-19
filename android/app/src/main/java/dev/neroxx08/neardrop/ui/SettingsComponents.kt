package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidSlider
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidToggle
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight

/** Flat rounded card used inside the Settings panels. */
@Composable
internal fun SheetCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Starlight.copy(alpha = 0.055f))
            .border(1.dp, Starlight.copy(alpha = 0.07f), shape)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
internal fun SheetCardTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp, bottom = 6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Starlight,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
internal fun SheetDivider() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(Starlight.copy(alpha = 0.08f)),
    )
}

@Composable
internal fun SheetInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = 0.55f),
            modifier = Modifier.weight(0.38f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Starlight,
            modifier = Modifier.weight(0.62f),
        )
    }
}

@Composable
internal fun SheetNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = Starlight.copy(alpha = 0.48f),
        modifier = modifier.padding(horizontal = 6.dp),
    )
}

@Composable
internal fun SheetToggleRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    backdrop: Backdrop,
    onSelect: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) Starlight else Starlight.copy(alpha = 0.4f),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Starlight.copy(alpha = if (enabled) 0.55f else 0.35f),
            )
        }
        Spacer(Modifier.width(12.dp))
        LiquidToggle(
            selected = { selected },
            onSelect = onSelect,
            backdrop = backdrop,
            enabled = enabled,
        )
    }
}

@Composable
internal fun SheetSliderBlock(
    title: String,
    valueText: () -> String,
    subtitle: String,
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    startLabel: String,
    endLabel: String,
    backdrop: Backdrop,
    enabled: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) Starlight else Starlight.copy(alpha = 0.4f),
                modifier = Modifier.weight(1f),
            )
            SheetSliderValueText(valueText = valueText, enabled = enabled)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Starlight.copy(alpha = if (enabled) 0.55f else 0.35f),
        )
        Spacer(Modifier.height(8.dp))
        LiquidSlider(
            value = value,
            onValueChange = { if (enabled) onValueChange(it) },
            valueRange = 0f..1f,
            visibilityThreshold = 0.01f,
            backdrop = backdrop,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.4f },
        )
        Spacer(Modifier.height(8.dp))
        val nearStart = value() < 0.5f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = startLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (nearStart) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (nearStart && enabled) HaloGold else Starlight.copy(alpha = 0.45f),
            )
            Text(
                text = endLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (!nearStart) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (!nearStart && enabled) HaloGold else Starlight.copy(alpha = 0.45f),
            )
        }
    }
}

/** Reads the slider value in its own scope so drags never recompose the whole card. */
@Composable
private fun SheetSliderValueText(valueText: () -> String, enabled: Boolean) {
    Text(
        text = valueText(),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = if (enabled) HaloGold else Starlight.copy(alpha = 0.35f),
    )
}
