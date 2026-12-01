package ru.alex009.apps.parking.assistant

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/** Cache static vector art without requesting oversized textures on older GPUs. */
internal fun Modifier.cachedDrawingLayer(): Modifier = graphicsLayer {
    compositingStrategy = if (size.width <= 4096f && size.height <= 4096f && size.width * size.height <= 2_097_152f)
        CompositingStrategy.Offscreen else CompositingStrategy.Auto
}
