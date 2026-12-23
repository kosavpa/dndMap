package com.example.myapplication.ui.chip.model

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

class Chip(
    var id: String,
    var name: String,
    var uri: Uri,
    baseSize: Dp,
    private val scaleProvider: () -> Float,
    private val gridSizeProvider: () -> Dp
) {

    private val initialBaseSize = baseSize

    var baseSize by mutableStateOf(baseSize)

    val size: Dp
        get() = (gridSizeProvider() + baseSize - initialBaseSize).coerceIn(16.dp, 256.dp)

    fun resizeBy(delta: Dp) {
        val targetSize = (size + delta).coerceIn(16.dp, 256.dp)
        baseSize = initialBaseSize + targetSize - gridSizeProvider()
    }

    var hp by mutableIntStateOf(0)

    var offset by mutableStateOf(Offset.Companion.Zero)
}
