package com.example.myapplication.ui.selectItem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewModelScope
import coil3.compose.rememberAsyncImagePainter
import com.example.myapplication.ui.common.model.ImageType
import com.example.myapplication.ui.common.model.UiViewModel
import com.example.myapplication.ui.common.util.delete
import com.example.myapplication.ui.common.util.loadSelectFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SelectItemScreen(
    viewModel: UiViewModel
) {
    val current = LocalContext.current

    val listState = rememberLazyListState()

    var trackHeightPx by remember { mutableIntStateOf(0) }

    var deletingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    val density = LocalDensity.current

    val scrollProgress by remember {
        derivedStateOf {
            val firstVisibleItem = listState.firstVisibleItemIndex

            val totalItems = listState.layoutInfo.totalItemsCount

            if (totalItems > 1) {
                (firstVisibleItem.toFloat() / (totalItems - 1)).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
    }

    val shouldLoadMore = remember {
        derivedStateOf {
            val lastVisibleItem = listState.layoutInfo
                .visibleItemsInfo
                .lastOrNull()

            lastVisibleItem?.index != 0
                    && lastVisibleItem?.index == listState.layoutInfo.totalItemsCount - 1
        }
    }

    LaunchedEffect(shouldLoadMore.value) {
        if (shouldLoadMore.value || viewModel.loadedSelectItems.isEmpty()) {
            loadSelectFiles(current, viewModel)
        }
    }

    AlertDialog(
        modifier = Modifier
            .width(600.dp)
            .height(460.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = { if (deletingIds.isEmpty()) viewModel.finishSelectItemsParams() },
        text = {
            Box(modifier = Modifier.fillMaxSize()) {
                deleteError?.let { Text(it, color = Color.Red, modifier = Modifier.align(Alignment.TopCenter)) }
                LazyColumn(state = listState) {
                    items(viewModel.loadedSelectItems, key = { it.id }) {
                        val onSelect = {
                            if (viewModel.imageLoadType == ImageType.MAP) {
                                viewModel.loadedSelectItems.forEach { item ->
                                    item.isSelected = item.id == it.id
                                }
                            } else {
                                it.isSelected = !it.isSelected
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start,
                            modifier = Modifier
                                .background(
                                    if (it.isSelected) Color.LightGray else Color.Transparent,
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .padding(4.dp)
                                .fillMaxSize()
                        ) {
                            Image(
                                painter = rememberAsyncImagePainter(model = it.uri),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(100.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onSelect)
                            )

                            Spacer(Modifier.width(20.dp))

                            IconButton(onClick = onSelect) {
                                Icon(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(
                                            if (it.isSelected) Color.Blue.copy(alpha = 0.4f) else Color.DarkGray.copy(
                                                alpha = 0.2f
                                            ),
                                            shape = RoundedCornerShape(20.dp)
                                        ),
                                    imageVector = Icons.Default.Check,
                                    contentDescription = ""
                                )
                            }

                            Spacer(Modifier.width(20.dp))

                            if (viewModel.imageLoadType == ImageType.CHIP) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextField(
                                            modifier = Modifier
                                                .background(
                                                    Color.DarkGray.copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(20.dp)
                                                ),
                                            value = it.name,
                                            onValueChange = { name: String ->
                                                it.name = name
                                            },
                                            textStyle = LocalTextStyle.current.copy(
                                                fontSize = 24.sp,
                                                textAlign = TextAlign.Center
                                            )
                                        )
                                    }

                                    Spacer(Modifier.width(20.dp))

                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton({ if (it.count > 1) it.count-- }) {
                                            Icon(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .background(
                                                        Color.DarkGray.copy(alpha = 0.2f),
                                                        shape = RoundedCornerShape(20.dp)
                                                    ),
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = ""
                                            )
                                        }

                                        Spacer(Modifier.width(20.dp))

                                        Text(
                                            modifier = Modifier
                                                .width(20.dp)
                                                .background(
                                                    Color.DarkGray.copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(20.dp)
                                                ),
                                            text = it.count.toString(),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 24.sp
                                        )

                                        Spacer(Modifier.width(20.dp))

                                        IconButton({ it.count++ }) {
                                            Icon(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .background(
                                                        Color.DarkGray.copy(alpha = 0.2f),
                                                        shape = RoundedCornerShape(20.dp)
                                                    ),
                                                imageVector = Icons.Default.Add,
                                                contentDescription = ""
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.weight(1f))
                            } else {
                                Text(
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .weight(1f)
                                        .background(
                                            Color.DarkGray.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(20.dp)
                                        ),
                                    textAlign = TextAlign.Center,
                                    text = it.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 24.sp
                                )
                            }

                            IconButton(
                                enabled = it.id !in deletingIds,
                                modifier = Modifier
                                    .padding(0.dp, 0.dp, 28.dp, 0.dp)
                                    .background(
                                        Color.DarkGray.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .size(32.dp),
                                onClick = {
                                    deletingIds = deletingIds + it.id
                                    viewModel.viewModelScope.launch {
                                        try {
                                            if (delete(it)) viewModel.deleteFromLoad(it)
                                            else deleteError = "Не удалось удалить изображение"
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            deleteError = "Не удалось удалить изображение"
                                        } finally {
                                            deletingIds = deletingIds - it.id
                                        }
                                    }
                                },
                                content = {
                                    Icon(
                                        Icons.Filled.Delete,
                                        "Удалить"
                                    )
                                }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(6.dp)
                        .padding(vertical = 12.dp)
                        .onGloballyPositioned {
                            trackHeightPx = it.size.height
                        }
                ) {
                    val thumbHeightPx = with(LocalDensity.current) { 40.dp.toPx() }

                    val offsetY = ((trackHeightPx - thumbHeightPx) * scrollProgress).toInt()

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .offset { IntOffset(x = 0, y = offsetY) }
                            .background(Color.Gray, RoundedCornerShape(3.dp))
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = deletingIds.isEmpty() && viewModel.loadedSelectItems.any { it.isSelected },
                onClick = {
                    viewModel.itemsSelected(density)
                }
            ) { Text("Ок", fontSize = 22.sp) }
        },
        dismissButton = {
            Button(
                enabled = deletingIds.isEmpty(),
                onClick = {
                    viewModel.finishSelectItemsParams()
                }
            ) { Text("Отмена", fontSize = 22.sp) }
        }
    )
}
