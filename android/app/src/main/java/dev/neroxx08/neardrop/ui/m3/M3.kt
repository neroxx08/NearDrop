package dev.neroxx08.neardrop.ui.m3

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape

/** Button styles mapped to the official Material 3 Expressive button set. */
enum class NdButtonStyle { Primary, Tonal, Outlined, Text, Danger }

/** Material 3 button with expressive pill shape and generous touch target. */
@Composable
fun NdButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: NdButtonStyle = NdButtonStyle.Primary,
    height: Dp = 54.dp,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val quietMotion = dev.neroxx08.neardrop.data.AppSettings.reduceMotion ||
        dev.neroxx08.neardrop.data.AppSettings.liteMode
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !quietMotion) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "button-press",
    )
    val m = modifier
        .heightIn(min = height)
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
    when (style) {
        NdButtonStyle.Primary -> Button(
            onClick = onClick,
            modifier = m,
            enabled = enabled,
            interactionSource = interaction,
            shape = CircleShape,
            contentPadding = contentPadding,
            content = content,
        )
        NdButtonStyle.Tonal -> FilledTonalButton(
            onClick = onClick,
            modifier = m,
            enabled = enabled,
            interactionSource = interaction,
            shape = CircleShape,
            contentPadding = contentPadding,
            content = content,
        )
        NdButtonStyle.Outlined -> OutlinedButton(
            onClick = onClick,
            modifier = m,
            enabled = enabled,
            interactionSource = interaction,
            shape = CircleShape,
            contentPadding = contentPadding,
            content = content,
        )
        NdButtonStyle.Text -> TextButton(
            onClick = onClick,
            modifier = m,
            enabled = enabled,
            interactionSource = interaction,
            shape = CircleShape,
            contentPadding = contentPadding,
            content = content,
        )
        NdButtonStyle.Danger -> Button(
            onClick = onClick,
            modifier = m,
            enabled = enabled,
            interactionSource = interaction,
            shape = CircleShape,
            contentPadding = contentPadding,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
            content = content,
        )
    }
}

/** Expressive Material 3 card: large rounded shape, tonal container, optional click. */
@Composable
fun NdCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = MaterialTheme.shapes.extraLargeIncreased,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = containerColor, contentColor = contentColor)
    val elevation = CardDefaults.cardElevation(
        defaultElevation = if (onClick != null) 1.dp else 0.dp,
        pressedElevation = if (onClick != null) 2.dp else 0.dp,
    )
    val m = if (border != null) modifier.border(border, shape) else modifier
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = m,
            shape = shape,
            colors = colors,
            elevation = elevation,
        ) {
            Column(Modifier.fillMaxWidth().padding(contentPadding), content = content)
        }
    } else {
        Card(modifier = m, shape = shape, colors = colors, elevation = elevation) {
            Column(Modifier.fillMaxWidth().padding(contentPadding), content = content)
        }
    }
}

/** Large expressive screen title with optional supporting subtitle. */
@Composable
fun NdHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    center: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmallEmphasized,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = if (center) TextAlign.Center else TextAlign.Start,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = if (center) TextAlign.Center else TextAlign.Start,
            )
        }
    }
}

/** Small uppercase section label using the expressive label style. */
@Composable
fun NdSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelLargeEmphasized,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** M3 pill tag (tonal by default, primary for emphasis). */
@Composable
fun NdTag(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMediumEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Official Material 3 Expressive wavy linear progress. */
@Composable
fun NdProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    LinearWavyProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color,
        trackColor = trackColor,
    )
}

/** Official Material 3 Expressive indeterminate wavy progress. */
@Composable
fun NdWavyLoading(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    LinearWavyProgressIndicator(
        modifier = modifier,
        color = color,
        trackColor = trackColor,
    )
}

/** Official Material 3 Expressive shape-morphing loading indicator. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NdLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    LoadingIndicator(modifier = modifier, color = color)
}

/** Expressive switch row. */
@Composable
fun NdSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled)
}

/** Material 3 slider using the expressive theme defaults. */
@Composable
fun NdSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
    )
}

/** Outlined Material 3 text field with expressive rounded corners. */
@Composable
fun NdTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = label?.let { { Text(it) } },
        placeholder = if (placeholder.isNotEmpty()) {
            { Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)) }
        } else null,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        leadingIcon = leadingIcon,
        shape = MaterialTheme.shapes.largeIncreased,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

/** M3 search field built on OutlinedTextField with a search icon. */
@Composable
fun NdSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search settings",
    trailing: (@Composable () -> Unit)? = null,
) {
    NdTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = placeholder,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {}),
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

@Composable
fun NdDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
    )
}

/** Rounded icon badge used in rows and cards. */
@Composable
fun NdIconBadge(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    size: Dp = 44.dp,
    shape: Shape = CircleShape,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides contentColor,
        ) { content() }
    }
}

/**
 * Decorative brand badge built from an official Material 3 Expressive
 * MaterialShape (Sunny), with the NearDrop up-arrow mark.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 72.dp) {
    val shape = MaterialShapes.Clover8Leaf.toShape()
    val container = MaterialTheme.colorScheme.primaryContainer
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.48f)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(width = w * 0.12f)
            drawLine(ink, Offset(w * 0.5f, h * 0.86f), Offset(w * 0.5f, h * 0.18f), strokeWidth = w * 0.12f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(ink, Offset(w * 0.20f, h * 0.46f), Offset(w * 0.5f, h * 0.16f), strokeWidth = w * 0.12f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(ink, Offset(w * 0.80f, h * 0.46f), Offset(w * 0.5f, h * 0.16f), strokeWidth = w * 0.12f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawRoundRect(
                color = ink,
                topLeft = Offset(w * 0.22f, h * 0.82f),
                size = Size(w * 0.56f, h * 0.06f),
                cornerRadius = CornerRadius(w * 0.04f),
            )
        }
    }
}

@Composable
fun NdEmptyHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
