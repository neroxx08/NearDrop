package dev.neroxx08.neardrop.ui.m3

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Material 3 Expressive swipe tab selector: a tonal pill sits behind the tabs
 * and follows the finger while dragging. On release it springs and snaps to
 * the nearest tab and commits it. Tapping a tab still selects it directly.
 *
 * The pill stretches and flattens slightly while held, in the spirit of the
 * expressive slider handle. Content colour animates with [LocalContentColor].
 */
@Composable
fun <T> NdSwipeTabs(
    options: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    inset: Dp = 5.dp,
    showIndicator: Boolean = true,
    shape: Shape = MaterialTheme.shapes.extraLargeIncreased,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    indicatorColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    activeContentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    onTick: () -> Unit = {},
    onConfirm: () -> Unit = {},
    content: @Composable (option: T, active: Boolean) -> Unit,
) {
    if (options.isEmpty()) return
    val count = options.size
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val position = remember { Animatable(selectedIndex.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var hoverIndex by remember { mutableIntStateOf(selectedIndex) }
    var widthPx by remember { mutableIntStateOf(0) }
    val insetPx = with(density) { inset.toPx() }
    val segmentPx = if (widthPx > 0) (widthPx - insetPx * 2f) / count else 0f
    val segmentPxState = rememberUpdatedState(segmentPx)
    val currentIndex by rememberUpdatedState(selectedIndex)
    val currentOnTick by rememberUpdatedState(onTick)
    val currentOnConfirm by rememberUpdatedState(onConfirm)
    val currentOnSelected by rememberUpdatedState(onSelected)

    // Follow external selection changes (tap, notification, swipe committed).
    LaunchedEffect(selectedIndex) {
        hoverIndex = selectedIndex
        if (!dragging) {
            position.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(dampingRatio = 0.70f, stiffness = 480f),
            )
        }
    }

    val stretch by animateFloatAsState(
        targetValue = if (dragging) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "swipe-tab-stretch",
    )
    val press by animateFloatAsState(
        targetValue = if (dragging) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "swipe-tab-press",
    )

    val snapSpec = spring<Float>(dampingRatio = 0.68f, stiffness = 460f)

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(containerColor)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(count) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragging = true
                        currentOnTick()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val segment = segmentPxState.value
                        if (segment > 0f) {
                            val next = (position.value + dragAmount / segment)
                                .coerceIn(0f, (count - 1).toFloat())
                            scope.launch { position.snapTo(next) }
                            val hover = next.roundToInt()
                            if (hover != hoverIndex) {
                                hoverIndex = hover
                                currentOnTick()
                            }
                        }
                    },
                    onDragEnd = {
                        dragging = false
                        val target = position.value.roundToInt().coerceIn(0, count - 1)
                        hoverIndex = target
                        scope.launch { position.animateTo(target.toFloat(), snapSpec) }
                        if (target != currentIndex) {
                            currentOnConfirm()
                            currentOnSelected(options[target])
                        }
                    },
                    onDragCancel = {
                        dragging = false
                        hoverIndex = currentIndex
                        scope.launch { position.animateTo(currentIndex.toFloat(), snapSpec) }
                    },
                )
            },
    ) {
        // Moving pill indicator, drawn under the tabs.
        if (segmentPx > 0f && showIndicator) {
            Box(
                modifier = Modifier
                    .padding(inset)
                    .offset { IntOffset((position.value * segmentPx).roundToInt(), 0) }
                    .width(with(density) { segmentPx.toDp() })
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = stretch
                        scaleY = press
                    }
                    .clip(CircleShape)
                    .background(indicatorColor),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(inset)
                .selectableGroup(),
        ) {
            options.forEachIndexed { index, option ->
                val interaction = remember { MutableInteractionSource() }
                val active = index == hoverIndex
                val itemColor by animateColorAsState(
                    targetValue = if (active) activeContentColor else contentColor,
                    animationSpec = tween(durationMillis = 160),
                    label = "swipe-tab-color",
                )
                val itemScale by animateFloatAsState(
                    targetValue = if (active) 1f else 0.94f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
                    label = "swipe-tab-scale",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(
                            selected = index == selectedIndex,
                            role = Role.Tab,
                            interactionSource = interaction,
                            indication = if (showIndicator) LocalIndication.current else null,
                            onClick = {
                                currentOnConfirm()
                                if (index != selectedIndex) currentOnSelected(option)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    CompositionLocalProvider(LocalContentColor provides itemColor) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            content(option, active)
                        }
                    }
                }
            }
        }
    }
}
