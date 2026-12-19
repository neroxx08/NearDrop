package dev.neroxx08.neardrop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.neroxx08.neardrop.ui.m3.NdButton
import dev.neroxx08.neardrop.ui.m3.NdButtonStyle
import dev.neroxx08.neardrop.ui.m3.NdTag
import dev.neroxx08.neardrop.ui.theme.AppTheme
import dev.neroxx08.neardrop.ui.theme.hexColor
import dev.neroxx08.neardrop.ui.theme.hsvColor
import dev.neroxx08.neardrop.util.Haptics
import kotlin.math.abs

/**
 * Material 3 Expressive accent color picker: a spectrum track with an official
 * Material 3 Slider, a live preview swatch and an Apply button. Dragging only
 * previews the color; [onApply] is called once when the user taps Apply, so the
 * app never recolors itself on every drag frame.
 */
@Composable
fun AccentColorPicker(
    hue: Float,
    onApply: (Float) -> Unit,
    haptics: Haptics,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val appliedHue = AppTheme.normalizeHue(hue)
    val draftHue = remember { mutableFloatStateOf(appliedHue) }
    // Follow the applied color when it changes outside this picker.
    LaunchedEffect(hue) { draftHue.floatValue = AppTheme.normalizeHue(hue) }
    val tickStep = remember { mutableIntStateOf((appliedHue / 30f).toInt()) }
    val appliedPreview = hsvColor(appliedHue, 0.72f, 0.95f)
    val draftPreview = hsvColor(AppTheme.normalizeHue(draftHue.floatValue), 0.72f, 0.95f)
    val changed = abs(AppTheme.normalizeHue(draftHue.floatValue) - appliedHue) > 0.01f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Accent color",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                AccentPreview(hueState = draftHue)
                Spacer(Modifier.height(6.dp))
                NdTag(
                    text = if (changed) "Preview" else "Applied",
                    containerColor = if (changed) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (changed) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        HueSpectrumSlider(
            hueState = draftHue,
            haptics = haptics,
            tickStep = tickStep,
            onHueChange = { picked -> draftHue.floatValue = AppTheme.normalizeHue(picked) },
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Applied ${hexColor(appliedPreview)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            NdTag(
                text = hexColor(draftPreview),
                containerColor = draftPreview.copy(alpha = 0.20f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(14.dp))
        NdButton(
            onClick = {
                val picked = AppTheme.normalizeHue(draftHue.floatValue)
                if (abs(picked - appliedHue) <= 0.01f) {
                    haptics.tick()
                } else {
                    haptics.select()
                    onApply(picked)
                }
            },
            style = if (changed) NdButtonStyle.Primary else NdButtonStyle.Tonal,
            modifier = Modifier.fillMaxWidth(),
            height = 48.dp,
        ) {
            Text(
                text = if (changed) "Apply color" else "Applied",
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
    }
}

/** Swatch and hex code of the color under the slider. Reads only its own state. */
@Composable
private fun AccentPreview(hueState: State<Float>) {
    val hue = AppTheme.normalizeHue(hueState.value)
    val color = hsvColor(hue, 0.72f, 0.95f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(color, hsvColor(hue, 0.86f, 0.80f)),
                    ),
                )
                .border(2.dp, MaterialTheme.colorScheme.surfaceBright, CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = hexColor(color),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Full-spectrum track built from a continuous hue gradient with the official
 * Material 3 Slider on top. The slider controls the hue from 0 to 360 degrees.
 */
@Composable
private fun HueSpectrumSlider(
    hueState: State<Float>,
    haptics: Haptics,
    tickStep: androidx.compose.runtime.MutableIntState,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hue = AppTheme.normalizeHue(hueState.value)
    val stops = remember {
        (0..12).map { i -> (i / 12f) to hsvColor(i * 30f, 0.72f, 0.95f) }.toTypedArray()
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .height(20.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(colorStops = stops)),
        )
        Slider(
            value = hue,
            onValueChange = { next ->
                val normalized = AppTheme.normalizeHue(next)
                onHueChange(normalized)
                val step = (normalized / 30f).toInt()
                if (step != tickStep.intValue) {
                    tickStep.intValue = step
                    haptics.tick()
                }
            },
            onValueChangeFinished = { haptics.select() },
            valueRange = 0f..360f,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = hsvColor(hue, 0.78f, 0.98f),
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
    }
}
