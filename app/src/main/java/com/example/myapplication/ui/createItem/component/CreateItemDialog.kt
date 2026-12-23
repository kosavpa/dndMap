package com.example.myapplication.ui.createItem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.example.myapplication.ui.common.model.UiViewModel
import com.example.myapplication.ui.common.model.ImageType
import com.example.myapplication.ui.common.util.ImageTooLargeException
import com.example.myapplication.ui.common.util.PreparedImageImport
import com.example.myapplication.ui.common.util.commitImageImport
import com.example.myapplication.ui.common.util.discardImageImport
import com.example.myapplication.ui.common.util.isValidImageName
import com.example.myapplication.ui.common.util.prepareImageImport
import com.example.myapplication.ui.loaderItem.component.ImageSourceResolver
import com.example.myapplication.ui.loaderItem.component.ImgLoader
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@Composable
fun CreateItemDialog(
    viewModel: UiViewModel
) {
    val current = LocalContext.current

    val coroutineScope = rememberCoroutineScope()
    var tmpImgName by remember { mutableStateOf(viewModel.imageName.orEmpty()) }
    var preparing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<PreparedImageImport?>(null) }
    var previewReadyFor by remember { mutableStateOf<PreparedImageImport?>(null) }
    var warningVisible by remember { mutableStateOf(false) }

    DisposableEffect(pendingImport) {
        val staged = pendingImport
        onDispose { staged?.let(::discardImageImport) }
    }

    val finishImport: (PreparedImageImport) -> Unit = { staged ->
        saving = true
        coroutineScope.launch {
            try {
                commitImageImport(staged, tmpImgName)
                pendingImport = null
                warningVisible = false
                viewModel.finishCreateItem()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                pendingImport = null
                warningVisible = false
                viewModel.imgLoadUri = null
                saveError = "Не удалось сохранить изображение. Выберите его снова."
            } finally {
                saving = false
            }
        }
    }

    val sourceUri = viewModel.imgLoadUri
    LaunchedEffect(sourceUri) {
        if (sourceUri != null) {
            preparing = true
            saveError = null
            pendingImport = null
            viewModel.imageName = tmpImgName
            try {
                pendingImport = prepareImageImport(current, viewModel)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ImageTooLargeException) {
                saveError = "Изображение больше 150 МБ. Выберите файл меньшего размера."
                viewModel.imgLoadUri = null
            } catch (e: Exception) {
                saveError = "Не удалось открыть изображение. Проверьте формат и источник."
                viewModel.imgLoadUri = null
            } finally {
                preparing = false
            }
        }
    }

    if (viewModel.isResolveImageSource) {
        ImageSourceResolver(viewModel)
    }

    if (viewModel.isPickImage) {
        ImgLoader(viewModel)
    }

    var painter: AsyncImagePainter? = null

    if (pendingImport != null) {
        val staged = pendingImport!!
        painter = rememberAsyncImagePainter(
            model = staged.temporary.toUri(),
            onSuccess = {
                if (pendingImport === staged) previewReadyFor = staged
            },
            onError = {
                if (pendingImport === staged && !saving) {
                    previewReadyFor = null
                    pendingImport = null
                    warningVisible = false
                    viewModel.imgLoadUri = null
                    saveError = "Не удалось открыть изображение. Выберите его снова."
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = { if (!saving && !warningVisible) viewModel.finishCreateItem() },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Text("Имя для изображения", fontSize = 22.sp)

                TextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = tmpImgName,
                    onValueChange = { tmpImgName = it; saveError = null }
                )
                if (tmpImgName.isNotEmpty() && !isValidImageName(tmpImgName)) {
                    Text("Имя не должно содержать /, \\ или служебный разделитель", color = Color.Red)
                }
                saveError?.let { Text(it, color = Color.Red) }

                Text("Изображение", fontSize = 22.sp)

                if (viewModel.imgLoadUri == null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(0.dp, 20.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Button(
                            enabled = isValidImageName(tmpImgName),
                            onClick = {
                                viewModel.imageName = tmpImgName

                                viewModel.toggleNeedResolveImageDialog()
                            }
                        ) { Text("Загрузить изображение", fontSize = 22.sp) }
                    }
                } else {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(0.dp, 20.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (preparing) Text("Подготовка изображения…")
                        if (!preparing && pendingImport == null) Text("Изображение не загружено")
                        if (pendingImport != null && painter != null) {
                            val isChip = pendingImport?.type == ImageType.CHIP
                            Image(
                                painter = painter,
                                contentDescription = "Предпросмотр изображения",
                                contentScale = if (isChip) ContentScale.Crop else ContentScale.Fit,
                                modifier = Modifier
                                    .size(100.dp)
                                    .then(if (isChip) Modifier.clip(CircleShape)
                                        .border(BorderStroke(4.dp, Color.Black), CircleShape)
                                    else Modifier)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !preparing && !saving && !warningVisible && pendingImport != null &&
                    previewReadyFor === pendingImport && isValidImageName(tmpImgName),
                onClick = {
                    pendingImport?.let { staged ->
                        if (staged.needsResolutionWarning) warningVisible = true
                        else finishImport(staged)
                    }
                }
            ) { Text("Ок", fontSize = 22.sp) }
        },
        dismissButton = {
            Button(
                enabled = !saving && !warningVisible,
                onClick = {
                    viewModel.finishCreateItem()
                }
            ) { Text("Отмена", fontSize = 22.sp) }
        }
    )

    pendingImport?.takeIf { warningVisible }?.let { staged ->
        AlertDialog(
            onDismissRequest = {
                if (!saving) warningVisible = false
            },
            title = { Text("Низкое разрешение") },
            text = {
                Text(
                    if (staged.type == ImageType.MAP) {
                        "Карта ${staged.width} × ${staged.height} px. Рекомендуется короткая сторона от 1024 px и не менее 2 млн пикселей. Сохранить всё равно?"
                    } else {
                        "Фишка ${staged.width} × ${staged.height} px. Рекомендуется минимум 256 px по каждой стороне. Сохранить всё равно?"
                    }
                )
            },
            confirmButton = {
                Button(enabled = !saving, onClick = {
                    finishImport(staged)
                }) { Text("Сохранить") }
            },
            dismissButton = {
                Button(enabled = !saving, onClick = {
                    warningVisible = false
                }) { Text("Отмена") }
            }
        )
    }
}
