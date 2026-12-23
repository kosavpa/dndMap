package com.example.myapplication

import android.graphics.Bitmap
import android.net.Uri
import android.content.ContextWrapper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.ui.common.model.ImageType
import com.example.myapplication.ui.common.model.UiViewModel
import com.example.myapplication.ui.createItem.component.CreateItemDialog
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class CreateItemDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test fun smallMapRequiresConfirmationBeforeSaving() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = File.createTempFile("small-map-", ".png", context.cacheDir)
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val name = "small-map-${UUID.randomUUID()}"
        val target = File(File(context.filesDir, ImageType.MAP.name), name)
        val model = UiViewModel().apply {
            startCreateItem(ImageType.MAP)
            imageName = name
            imageFromGallery()
            setLoadUri(Uri.fromFile(source))
        }
        try {
            compose.setContent {
                if (model.isNeedOpenItemCreationScreen) CreateItemDialog(model)
            }
            compose.waitUntil(10_000) {
                try {
                    compose.onNodeWithText("Ок").assertIsEnabled()
                    true
                } catch (_: AssertionError) {
                    false
                }
            }
            compose.onNodeWithText("Ок").performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Низкое разрешение").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(!target.exists())
            compose.onNodeWithText("Сохранить").performClick()
            compose.waitUntil(10_000) { target.exists() && !model.isNeedOpenItemCreationScreen }
        } finally {
            target.delete()
            source.delete()
        }
    }

    @Test fun invalidImageAllowsChoosingAnotherSource() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = File.createTempFile("invalid-map-", ".txt", context.cacheDir)
        source.writeText("not an image")
        val model = UiViewModel().apply {
            startCreateItem(ImageType.MAP)
            imageName = "invalid-map"
            imageFromGallery()
            setLoadUri(Uri.fromFile(source))
        }
        try {
            compose.setContent {
                if (model.isNeedOpenItemCreationScreen) CreateItemDialog(model)
            }
            compose.waitUntil(10_000) { model.imgLoadUri == null }
            compose.onNodeWithText("Загрузить изображение").assertExists()
        } finally {
            source.delete()
        }
    }

    @Test fun failedCommitReturnsToImageSelection() {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(targetContext.cacheDir, "failed-commit-${UUID.randomUUID()}").apply { mkdirs() }
        val context = object : ContextWrapper(targetContext) {
            override fun getFilesDir(): File = root
            override fun getCacheDir(): File = root
        }
        val source = File.createTempFile("commit-source-", ".png", targetContext.cacheDir)
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val model = UiViewModel().apply {
            startCreateItem(ImageType.MAP)
            imageName = "map"
            imageFromGallery()
            setLoadUri(Uri.fromFile(source))
        }
        val destination = File(root, "MAP")
        try {
            compose.setContent {
                CompositionLocalProvider(LocalContext provides context) {
                    if (model.isNeedOpenItemCreationScreen) CreateItemDialog(model)
                }
            }
            compose.waitUntil(10_000) {
                try {
                    compose.onNodeWithText("Ок").assertIsEnabled()
                    true
                } catch (_: AssertionError) {
                    false
                }
            }
            assertTrue(destination.delete())
            destination.writeText("blocks rename")
            compose.onNodeWithText("Ок").performClick()
            compose.onNodeWithText("Сохранить").performClick()
            compose.waitUntil(10_000) { model.imgLoadUri == null }
            compose.onNodeWithText("Загрузить изображение").assertExists()
            compose.onNodeWithText("Не удалось сохранить изображение. Выберите его снова.").assertExists()
        } finally {
            source.delete()
            destination.delete()
            File(root, "pending-image-imports").delete()
            root.delete()
        }
    }
}
