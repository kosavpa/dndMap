package com.example.myapplication.ui.common.util

import android.content.Context
import android.graphics.BitmapFactory
import androidx.core.net.toFile
import androidx.core.net.toUri
import com.example.myapplication.ui.common.model.ImageType
import com.example.myapplication.ui.common.model.UiViewModel
import com.example.myapplication.ui.selectItem.model.SelectItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URL
import java.util.UUID

private const val FILE_SEPARATOR = "?$?"
private const val PENDING_DIR = "pending-image-imports"
private const val STALE_IMPORT_AGE_MS = 60 * 60 * 1000L
const val MAX_IMAGE_BYTES = 150_000_000L

class ImageTooLargeException : IOException("Image exceeds 150 MB")

class PreparedImageImport internal constructor(
    val type: ImageType,
    val name: String,
    val width: Int,
    val height: Int,
    internal val temporary: File,
    internal val destinationDirectory: File
) {
    val needsResolutionWarning: Boolean
        get() = isLowResolution(type, width, height)
}

fun isLowResolution(type: ImageType, width: Int, height: Int): Boolean = when (type) {
    ImageType.MAP -> minOf(width, height) < 1024 || width.toLong() * height < 2_000_000L
    ImageType.CHIP -> width < 256 || height < 256
}

fun isValidImageName(name: String): Boolean =
    name.isNotBlank() && name != "." && name != ".." &&
        name.none { it == '/' || it == '\\' || it == '\u0000' } &&
        !name.contains(FILE_SEPARATOR)

fun imageFile(dir: File, name: String): File {
    require(isValidImageName(name)) { "Invalid image name" }
    return File(dir, name)
}

fun copyWithLimit(input: InputStream, output: OutputStream, maxBytes: Long) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var copied = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        copied += count
        if (copied > maxBytes) throw ImageTooLargeException()
        output.write(buffer, 0, count)
    }
}

suspend fun prepareImageImport(context: Context, viewModel: UiViewModel): PreparedImageImport {
    val type = requireNotNull(viewModel.imageLoadType) { "Image type is required" }
    val name = requireNotNull(viewModel.imageName) { "Image name is required" }
    val uri = requireNotNull(viewModel.imgLoadUri) { "Image URI is required" }
    val fromGallery = viewModel.isFromGallery
    return withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, type.name)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Cannot create image directory")
        imageFile(dir, name)
        val pendingDir = File(context.cacheDir, PENDING_DIR)
        if (!pendingDir.isDirectory && !pendingDir.mkdirs()) throw IOException("Cannot create import directory")
        val temporary = File.createTempFile("import-", ".tmp", pendingDir)
        try {
            val input = if (fromGallery) {
                context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open image")
            } else {
                URL(uri.toString()).openStream()
            }
            input.use { source ->
                temporary.outputStream().use { destination ->
                    copyWithLimit(source, destination, MAX_IMAGE_BYTES)
                }
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temporary.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw IOException("Unsupported image format")
            }
            PreparedImageImport(type, name, bounds.outWidth, bounds.outHeight, temporary, dir)
        } catch (error: Throwable) {
            temporary.delete()
            pendingDir.delete()
            throw error
        }
    }
}

suspend fun commitImageImport(prepared: PreparedImageImport, name: String = prepared.name): File = withContext(Dispatchers.IO) {
    try {
        val preferred = imageFile(prepared.destinationDirectory, name)
        val target = if (preferred.exists()) {
            File(prepared.destinationDirectory, "$name$FILE_SEPARATOR${UUID.randomUUID()}")
        } else preferred
        if (!prepared.temporary.renameTo(target)) throw IOException("Cannot finish image import")
        target
    } finally {
        discardImageImport(prepared)
    }
}

fun discardImageImport(prepared: PreparedImageImport) {
    prepared.temporary.delete()
    prepared.temporary.parentFile?.delete()
}

suspend fun save(context: Context, viewModel: UiViewModel): File =
    commitImageImport(prepareImageImport(context, viewModel))

suspend fun delete(item: SelectItem): Boolean = withContext(Dispatchers.IO) {
    val file = item.uri.toFile()
    !file.exists() || file.delete()
}

suspend fun loadSelectFiles(context: Context, viewModel: UiViewModel) {
    val type = checkNotNull(viewModel.imageLoadType) { "Image type is required" }
    val names = viewModel.selectViewModel.fileNames ?: withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, type.name)
        val pendingDir = File(context.cacheDir, PENDING_DIR)
        val staleBefore = System.currentTimeMillis() - STALE_IMPORT_AGE_MS
        pendingDir.listFiles()?.filter { it.isFile && it.lastModified() < staleBefore }
            ?.forEach { it.delete() }
        pendingDir.delete()
        dir.listFiles()?.filter { it.isFile }?.map { it.name }?.sorted() ?: emptyList()
    }.also { viewModel.selectViewModel.fileNames = it }
    val start = viewModel.selectViewModel.nextFileIndex
    if (start >= names.size) return
    val dir = File(context.filesDir, type.name)
    val page = names.drop(start).take(viewModel.lazyLoadedItems)
    viewModel.selectViewModel.nextFileIndex += page.size
    viewModel.loadedSelectItems = viewModel.loadedSelectItems + page.map { createSelectItem(it, dir) }
}

fun createSelectItem(name: String, dir: File): SelectItem =
    SelectItem(name.substringBefore(FILE_SEPARATOR), name, File(dir, name).toUri())
