package com.example.myapplication.ui.drawer.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import coil3.compose.rememberAsyncImagePainter
import com.example.myapplication.R
import com.example.myapplication.ui.chip.component.ChipToken
import com.example.myapplication.ui.common.model.UiViewModel
import kotlin.math.floor

@Composable
fun ImageDrawer(viewModel: UiViewModel) {
    checkNotNull(viewModel.selectedMapUri, { "Image uri is required!" })

    val painter = rememberAsyncImagePainter(
        viewModel.selectedMapUri
    )

    Box(Modifier.fillMaxSize().onSizeChanged { viewModel.canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = viewModel.scale
                scaleY = viewModel.scale
                translationX = viewModel.offset.x * viewModel.scale
                translationY = viewModel.offset.y * viewModel.scale
                transformOrigin = TransformOrigin.Center
            }
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures(true) { _, pan, _, _ ->
                            if (viewModel.offsetPermitted) {
                                viewModel.offset = clampMapOffset(viewModel.offset + pan, viewModel.scale, viewModel.canvasSize)
                            }
                        }
                    }
            ) {
                with(painter) {
                    draw(size)
                    if (viewModel.showGrid) {
                        drawVerticalLines(viewModel)
                        drawHorizontalLines(viewModel)
                    }
                }
            }
            viewModel.chips.forEach { chip ->
                key(chip.id) {
                    var chipSize by remember { mutableStateOf(IntSize.Zero) }
                    ChipToken(
                        chip,
                        { dragAmount ->
                            chip.offset = clampChipOffset(
                                chip.offset + dragAmount, chipSize, viewModel.canvasSize,
                                viewModel.scale, viewModel.offset
                            )
                        },
                        { viewModel.removeChip(chip) },
                        { chipSize = it }
                    )
                }
            }
        }

        AnimatedVisibility(
            viewModel.boxSizeControllerIsVisible(),
            Modifier
                .align(Alignment.BottomCenter)
        ) {
            Column(Modifier.align(Alignment.BottomEnd)) {
                if (viewModel.scaleControllerBoxIsVisible) {
                    Slider(
                        modifier = Modifier
                            .padding(64.dp, 0.dp)
                            .fillMaxWidth(),
                        value = viewModel.scale,
                        onValueChange = {
                            viewModel.scale = it
                            viewModel.offset = clampMapOffset(viewModel.offset, it, viewModel.canvasSize)
                        },
                        steps = 100,
                        valueRange = 1f..4f
                    )
                }

                if (viewModel.gridSizeControllerBoxIsVisible && viewModel.showGrid) {
                    Slider(
                        modifier = Modifier
                            .padding(64.dp, 0.dp)
                            .fillMaxWidth(),
                        value = viewModel.cellSize,
                        onValueChange = { viewModel.cellSize = it },
                        valueRange = viewModel.cellSizeRange
                    )
                }
            }
        }

        Column(Modifier.align(Alignment.BottomStart)) {
            IconButton(
                modifier = Modifier.align(Alignment.Start),
                onClick = {
                    viewModel.offsetPermitted = !viewModel.offsetPermitted
                },
                content = {
                    Icon(
                        Icons.Filled.Lock,
                        "",
                        tint = Color.Black.copy(alpha = if (viewModel.offsetPermitted) 1f else 0.7f)
                    )
                }
            )

            IconButton(
                modifier = Modifier.align(Alignment.Start),
                onClick = {
                    viewModel.offset = Offset(0f, 0f)
                },
                content = {
                    Icon(
                        painterResource(R.drawable.refresh_map),
                        ""
                    )
                }
            )

            IconButton(
                modifier = Modifier.align(Alignment.Start),
                onClick = {
                    viewModel.scaleControllerBoxIsVisible =
                        !viewModel.scaleControllerBoxIsVisible
                },
                content = {
                    Icon(Icons.Filled.Search, "")
                }
            )

            IconButton(
                modifier = Modifier.align(Alignment.Start),
                onClick = {
                    viewModel.gridSizeControllerBoxIsVisible =
                        !viewModel.gridSizeControllerBoxIsVisible
                },
                content = {
                    Icon(painterResource(R.drawable.grid), "")
                }
            )
        }
    }
}

private fun clampMapOffset(offset: Offset, scale: Float, size: Size): Offset {
    if (size.width <= 0f || size.height <= 0f) return Offset.Zero
    val maxX = size.width * (scale - 1f) / (2f * scale)
    val maxY = size.height * (scale - 1f) / (2f * scale)
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

private fun clampChipOffset(
    offset: Offset, chipSize: IntSize, canvasSize: Size, scale: Float, mapOffset: Offset
): Offset {
    if (chipSize == IntSize.Zero || canvasSize.width <= 0f || canvasSize.height <= 0f) return offset
    val left = canvasSize.width * (1f - 1f / scale) / 2f - mapOffset.x
    val top = canvasSize.height * (1f - 1f / scale) / 2f - mapOffset.y
    val right = left + canvasSize.width / scale
    val bottom = top + canvasSize.height / scale
    return Offset(
        offset.x.coerceIn(left, (right - chipSize.width).coerceAtLeast(left)),
        offset.y.coerceIn(top, (bottom - chipSize.height).coerceAtLeast(top))
    )
}

private fun DrawScope.drawVerticalLines(viewModel: UiViewModel) {
    val countX = floor(viewModel.canvasSize.width / viewModel.cellSize).toInt()

    val leftoverX = viewModel.canvasSize.width - viewModel.cellSize * countX

    val stepX = viewModel.cellSize + leftoverX / countX

    var x = 0f

    while (x <= viewModel.canvasSize.width) {
        drawLine(
            color = Color.Black,
            start = Offset(x, 0f),
            end = Offset(x, viewModel.canvasSize.height),
            strokeWidth = 1.5.dp.toPx()
        )

        x += stepX
    }
}

private fun DrawScope.drawHorizontalLines(viewModel: UiViewModel) {
    val countY = floor(viewModel.canvasSize.height / viewModel.cellSize).toInt()

    val leftoverY = viewModel.canvasSize.height - viewModel.cellSize * countY

    val stepY = viewModel.cellSize + leftoverY / countY

    var y = 0f

    while (y <= viewModel.canvasSize.height) {
        drawLine(
            color = Color.Black,
            start = Offset(0f, y),
            end = Offset(viewModel.canvasSize.width, y),
            strokeWidth = 1.5.dp.toPx()
        )

        y += stepY
    }
}
