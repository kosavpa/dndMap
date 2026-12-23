package com.example.myapplication

import android.net.Uri
import android.content.ContextWrapper
import android.graphics.Bitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.chip.model.Chip
import com.example.myapplication.ui.chip.component.parseHpInput
import com.example.myapplication.ui.common.model.ImageType
import com.example.myapplication.ui.common.model.UiViewModel
import com.example.myapplication.ui.common.util.imageFile
import com.example.myapplication.ui.common.util.isValidImageName
import com.example.myapplication.ui.common.util.loadSelectFiles
import com.example.myapplication.ui.common.util.copyWithLimit
import com.example.myapplication.ui.common.util.ImageTooLargeException
import com.example.myapplication.ui.common.util.isLowResolution
import com.example.myapplication.ui.common.util.prepareImageImport
import com.example.myapplication.ui.common.util.commitImageImport
import com.example.myapplication.ui.common.util.save
import com.example.myapplication.ui.selectItem.model.SelectItem
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID

class ConfirmedFindingsTest {
    @Test fun imageNameCannotEscapeDirectory() {
        listOf("../other", "/absolute", "..", "a\\b", "", "a?$?b")
            .forEach { assertFalse(it, isValidImageName(it)) }
        assertEquals(File("/data/user/0/app/files/MAP", "map"),
            imageFile(File("/data/user/0/app/files/MAP"), "map"))
    }

    @Test fun emptyMapSelectionKeepsDialogOpen() {
        val model = UiViewModel()
        model.startSelectMap()
        model.itemsSelected(Density(1f))
        assertTrue(model.isNeedOpenSelectScreen)
        assertNull(model.selectedMapUri)
    }

    @Test fun emptyTokenSelectionKeepsDialogOpen() {
        val model = UiViewModel()
        model.startSelectChip()
        model.loadedSelectItems = listOf(SelectItem("hero", "hero", Uri.parse("file:///hero")))
        model.itemsSelected(Density(1f))
        assertTrue(model.isNeedOpenSelectScreen)
        assertTrue(model.chips.isEmpty())
    }

    @Test fun deletingActiveMapClearsSession() {
        val model = UiViewModel()
        val item = SelectItem("map", "map", Uri.parse("file:///data/user/0/app/files/MAP/map"))
        model.startSelectMap()
        item.isSelected = true
        model.loadedSelectItems = listOf(item)
        model.itemsSelected(Density(1f))
        assertEquals(item.uri, model.selectedMapUri)
        model.finishSelectItemsParams()
        model.deleteFromLoad(item)
        assertNull(model.selectedMapUri)
        assertTrue(model.chips.isEmpty())
    }

    @Test fun selectingMoreTokensKeepsExistingPositionsAndSwitchingMapClearsThem() {
        val model = UiViewModel()
        model.canvasSize = Size(800f, 600f)
        val density = Density(1f)
        val token = SelectItem("hero", "hero", Uri.parse("file:///hero"))
        token.isSelected = true

        model.startSelectChip()
        model.loadedSelectItems = listOf(token)
        model.itemsSelected(density)
        val first = model.chips.single()
        assertEquals(Offset(72f, 72f), first.offset)
        first.offset = Offset(200f, 180f)

        model.startSelectChip()
        model.loadedSelectItems = listOf(SelectItem("hero", "hero", token.uri).apply { isSelected = true })
        model.itemsSelected(density)
        assertEquals(2, model.chips.size)
        assertSame(first, model.chips.first())
        assertEquals(Offset(200f, 180f), first.offset)
        assertEquals(Offset(151f, 72f), model.chips.last().offset)
        assertNotEquals(first.id, model.chips.last().id)

        val map = SelectItem("new map", "new map", Uri.parse("file:///new-map")).apply { isSelected = true }
        model.startSelectMap()
        model.loadedSelectItems = listOf(map)
        model.itemsSelected(density)
        assertEquals(map.uri, model.selectedMapUri)
        assertTrue(model.chips.isEmpty())
    }

    @Test fun tokenResizeChangesAndClampsSize() {
        var gridSize = 63.dp
        val chip = Chip("1", "chip", Uri.EMPTY, 63.dp, { 2f }, { gridSize })
        chip.resizeBy(5.dp)
        assertEquals(68.dp, chip.size)
        gridSize = 93.dp
        assertEquals(98.dp, chip.size)
        chip.resizeBy((-1000).dp)
        assertEquals(16.dp, chip.size)
    }

    @Test fun hpInputRejectsOverflow() {
        assertNull(parseHpInput("999999999999999999999"))
        assertNull(parseHpInput("-1"))
        assertEquals(42, parseHpInput("42"))
    }

    @Test fun duplicateImportCreatesDistinctFiles() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = File.createTempFile("source-", ".png", context.cacheDir)
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val name = "test-${UUID.randomUUID()}"
        val model = UiViewModel()
        model.startCreateItem(ImageType.MAP)
        model.imageFromGallery()
        model.setLoadUri(Uri.fromFile(source))
        model.imageName = name
        var first: File? = null
        var second: File? = null
        try {
            val prepared = prepareImageImport(context, model)
            assertEquals(4, prepared.width)
            assertEquals(4, prepared.height)
            assertTrue(prepared.needsResolutionWarning)
            first = commitImageImport(prepared)
            second = save(context, model)
            assertNotEquals(first, second)
            assertEquals(source.readBytes().toList(), first.readBytes().toList())
            assertEquals(source.readBytes().toList(), second.readBytes().toList())
        } finally {
            first?.delete()
            second?.delete()
            source.delete()
        }
    }

    @Test fun resolutionWarningsUseImageType() {
        assertTrue(isLowResolution(ImageType.MAP, 1024, 1024))
        assertFalse(isLowResolution(ImageType.MAP, 1920, 1080))
        assertFalse(isLowResolution(ImageType.MAP, 1500, 1500))
        assertTrue(isLowResolution(ImageType.CHIP, 255, 512))
        assertFalse(isLowResolution(ImageType.CHIP, 256, 256))
    }

    @Test fun copyingStopsBeforeExceedingByteLimit() {
        val content = ByteArray(11)
        val destination = ByteArrayOutputStream()
        try {
            copyWithLimit(ByteArrayInputStream(content), destination, 10)
            fail("Expected size limit")
        } catch (_: ImageTooLargeException) {
            assertTrue(destination.size() <= 10)
        }
        val exact = ByteArrayOutputStream()
        copyWithLimit(ByteArrayInputStream(content.copyOf(10)), exact, 10)
        assertEquals(10, exact.size())
    }

    @Test fun failedImportLeavesNoImageOrTemporaryFile() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "missing-${UUID.randomUUID()}"
        val model = UiViewModel()
        model.startCreateItem(ImageType.MAP)
        model.imageFromGallery()
        model.setLoadUri(Uri.parse("content://invalid.provider/$name"))
        model.imageName = name
        val dir = File(context.filesDir, ImageType.MAP.name)
        val before: Set<String> = dir.list()?.toSet() ?: emptySet()
        try {
            save(context, model)
            fail("Missing image must fail")
        } catch (_: Exception) {
            val after: Set<String> = dir.list()?.toSet() ?: emptySet()
            assertEquals(before, after)
        }
    }

    @Test fun nonImageIsRejectedWithoutLibraryEntry() = runBlocking {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(targetContext.cacheDir, "invalid-${UUID.randomUUID()}").apply { mkdirs() }
        val context = object : ContextWrapper(targetContext) {
            override fun getFilesDir(): File = root
            override fun getCacheDir(): File = root
        }
        val source = File(root, "source.txt").apply { writeText("not an image") }
        val model = UiViewModel()
        model.startCreateItem(ImageType.MAP)
        model.imageFromGallery()
        model.setLoadUri(Uri.fromFile(source))
        model.imageName = "invalid"
        try {
            try {
                prepareImageImport(context, model)
                fail("Expected unsupported format")
            } catch (_: java.io.IOException) {
                assertFalse(File(File(root, "MAP"), "invalid").exists())
                assertFalse(File(root, "pending-image-imports").exists())
            }
        } finally {
            source.delete()
            File(root, "MAP").delete()
            root.delete()
        }
    }

    @Test fun libraryPagesStayUniqueAfterDeletion() = runBlocking {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(targetContext.cacheDir, "library-${UUID.randomUUID()}").apply { mkdirs() }
        val context = object : ContextWrapper(targetContext) {
            override fun getFilesDir(): File = root
            override fun getCacheDir(): File = root
        }
        val dir = File(root, ImageType.CHIP.name).apply { mkdirs() }
        val prefix = "page-${UUID.randomUUID()}-"
        val files = (0 until 10).map { File(dir, "$prefix$it").apply { writeText("image") } }
        val model = UiViewModel()
        model.startSelectChip()
        try {
            loadSelectFiles(context, model)
            val first = model.loadedSelectItems.first { it.id.startsWith(prefix) }
            assertTrue(first.uri.toString().startsWith("file:"))
            first.uri.path?.let { File(it).delete() }
            model.deleteFromLoad(first)
            loadSelectFiles(context, model)
            val ids = model.loadedSelectItems.map { it.id }.filter { it.startsWith(prefix) }
            assertEquals(9, ids.size)
            assertEquals(ids.size, ids.toSet().size)
        } finally {
            files.forEach { it.delete() }
            dir.delete()
            root.delete()
        }
    }

    @Test fun interruptedImportIsNotShownInLibrary() = runBlocking {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(targetContext.cacheDir, "interrupted-${UUID.randomUUID()}").apply { mkdirs() }
        val context = object : ContextWrapper(targetContext) {
            override fun getFilesDir(): File = root
            override fun getCacheDir(): File = root
        }
        val dir = File(root, ImageType.MAP.name).apply { mkdirs() }
        val pending = File(root, "pending-image-imports").apply { mkdirs() }
        val partial = File(pending, "import-stale.tmp").apply {
            writeText("partial")
            setLastModified(System.currentTimeMillis() - 2 * 60 * 60 * 1000L)
        }
        val valid = File(dir, "valid").apply { writeText("image") }
        val model = UiViewModel()
        model.startSelectMap()
        try {
            loadSelectFiles(context, model)
            assertEquals(listOf("valid"), model.loadedSelectItems.map { it.id })
            assertFalse(partial.exists())
        } finally {
            partial.delete()
            pending.delete()
            valid.delete()
            dir.delete()
            root.delete()
        }
    }
}
