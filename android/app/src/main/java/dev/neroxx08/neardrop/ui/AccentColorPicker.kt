package dev.neroxx08.neardrop.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidSlider
import dev.neroxx08.neardrop.ui.theme.AppTheme
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.util.Haptics
import kotlin.math.roundToInt

/**
 * Accent color selector shared by Settings and Setup: a liquid slider snapped
 * to each color, plus a row of color dots. Picking a color never changes the
 * active theme by itself; the caller saves it for the next app start.
 */
@Composable
fun AccentColorPicker(
    selected: AppTheme,
    onSelect: (AppTheme) -> Unit,
    backdrop: Backdrop,
    haptics: Haptics,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val themes = AppTheme.entries
    val selectedIndex = themes.indexOf(selected).coerceIn(0, themes.lastIndex)
    var sliderValue by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex) {
        if (sliderValue != selectedIndex.toFloat()) sliderValue = selectedIndex.toFloat()
    }
    val currentOnSelect by rememberUpdatedState(onSelect)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Accent color",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Starlight,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Starlight.copy(alpha = 0.55f),
                )
            }
            Spacer(Modifier.width(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(selected.tabAccent, selected.buttonTint)),
                        ),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = selected.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = HaloGold,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        LiquidSlider(
            value = { sliderValue },
            onValueChange = { raw ->
                val next = raw.roundToInt().coerceIn(0, themes.lastIndex)
                if (next != sliderValue.roundToInt()) {
                    sliderValue = next.toFloat()
                    haptics.select()
                    currentOnSelect(themes[next])
                }
            },
            valueRange = 0f..themes.lastIndex.toFloat(),
            visibilityThreshold = 0.01f,
            backdrop = backdrop,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            steps = themes.lastIndex,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            themes.forEachIndexed { index, theme ->
                val active = index == selectedIndex
                val scale by animateFloatAsState(
                    targetValue = if (active) 1.25f else 1f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
                    label = "accent-dot-${theme.id}",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!active) {
                                haptics.select()
                                onSelect(theme)
                            }
                        }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(theme.tabAccent, theme.buttonTint)),
                            )
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) Starlight else Color.White.copy(alpha = 0.18f),
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val saved = AppSettings.nextTheme
        Text(
            text = if (saved != AppSettings.theme) {
                "Restart NearDrop to use ${saved.label}."
            } else {
                "${AppSettings.theme.label} is active."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (saved != AppSettings.theme) HaloGold else Starlight.copy(alpha = 0.45f),
        )
    }
}
