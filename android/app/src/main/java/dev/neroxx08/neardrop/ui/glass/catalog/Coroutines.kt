package dev.neroxx08.neardrop.ui.glass.catalog

import androidx.compose.runtime.withFrameNanos

// Same as AndroidLiquidGlass catalog/utils/Coroutines.kt (androidMain uses kotlinx.coroutines.android.awaitFrame).
suspend fun awaitFrame() {
    withFrameNanos { }
}
