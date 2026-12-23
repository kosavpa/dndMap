package com.example.myapplication.ui.common.model

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.example.myapplication.ui.chip.enums.AdditionalIfoName
import com.example.myapplication.ui.chip.model.Chip
import com.example.myapplication.ui.createItem.model.CreateViewModel
import com.example.myapplication.ui.drawer.model.DrawerViewModel
import com.example.myapplication.ui.selectItem.model.SelectItem
import com.example.myapplication.ui.selectItem.model.SelectViewModel
import java.util.UUID

class UiViewModel : ViewModel() {

    var isNeedHighlightMenu by mutableStateOf(true)

    var backgroundIsViewed by mutableStateOf(true)

    var drawerViewModel = DrawerViewModel()

    val cellSizeRange: ClosedFloatingPointRange<Float>
        get() {
            return drawerViewModel.cellSizeRange
        }

    var cellSize: Float
        get() {
            return drawerViewModel.cellSize
        }
        set(value) {
            drawerViewModel.cellSize = value
        }

    var canvasSize: Size
        get() {
            return drawerViewModel.canvasSize
        }
        set(value) {
            drawerViewModel.canvasSize = value
        }

    var scale: Float
        get() {
            return drawerViewModel.scale
        }
        set(value) {
            drawerViewModel.scale = value
        }

    var offset: Offset
        get() {
            return drawerViewModel.offset
        }
        set(value) {
            drawerViewModel.offset = value
        }

    var offsetPermitted: Boolean
        get() {
            return drawerViewModel.offsetPermitted
        }
        set(value) {
            drawerViewModel.offsetPermitted = value
        }

    fun toggleShowGrid() {
        drawerViewModel.toggleShowGrid()
    }

    fun boxSizeControllerIsVisible(): Boolean {
        return drawerViewModel.boxSizeControllerIsVisible()
    }

    var scaleControllerBoxIsVisible: Boolean
        get() {
            return drawerViewModel.scaleControllerBoxIsVisible
        }
        set(value) {
            drawerViewModel.scaleControllerBoxIsVisible = value
        }

    var gridSizeControllerBoxIsVisible: Boolean
        get() {
            return drawerViewModel.gridSizeControllerBoxIsVisible
        }
        set(value) {
            drawerViewModel.gridSizeControllerBoxIsVisible = value
        }

    var showGrid: Boolean
        get() {
            return drawerViewModel.showGrid
        }
        set(value) {
            drawerViewModel.showGrid = value
        }

    val selectViewModel = SelectViewModel()

    val lazyLoadedItems: Int
        get() {
            return selectViewModel.lazyLoadedItems
        }

    var loadedSelectItems: List<SelectItem>
        get() {
            return selectViewModel.loadedSelectItems
        }
        set(value) {
            selectViewModel.loadedSelectItems = value
        }

    val isNeedOpenSelectScreen: Boolean
        get() {
            return selectViewModel.isNeedOpenSelectScreen
        }

    var chips by mutableStateOf(emptyList<Chip>())

    fun removeChip(chip: Chip) {
        val updatedChips = chips.toMutableList()

        updatedChips.remove(chip)

        chips = updatedChips.toList()
    }

    var imageLoadType: ImageType?
        get() {
            if (selectViewModel.isNeedOpenSelectScreen) {
                return selectViewModel.imageLoadType
            }

            if (createViewModel.isNeedOpenItemCreationScreen) {
                return createViewModel.imageLoadType
            }

            return null
        }
        set(value) {
            if (selectViewModel.isNeedOpenSelectScreen) {
                selectViewModel.imageLoadType = value
            }

            if (createViewModel.isNeedOpenItemCreationScreen) {
                createViewModel.imageLoadType = value
            }
        }

    var selectedMapUri by mutableStateOf<Uri?>(null)

    fun startSelectMap() {
        selectViewModel.startSelectMap()
    }

    fun itemsSelected(density: Density) {
        val selectedItems = selectViewModel.loadedSelectItems.filter { it.isSelected }
        if (selectedItems.isEmpty()) return
        if (selectViewModel.imageLoadType == ImageType.MAP) {
            selectedMapUri = selectedItems.first().uri
            chips = emptyList()
        } else {
            val newChips = selectedItems
                .flatMap {
                    mutableListOf<Chip>().apply {
                        (1..it.count).forEach { i ->
                            val name = it.name.trim().ifEmpty { it.originalName }
                            val chip = Chip(
                                UUID.randomUUID().toString(),
                                if (it.count > 1) "$name $i" else name,
                                it.uri,
                                with(density) { cellSize.toDp() },
                                { scale }
                            )
                            { with(density) { cellSize.toDp() } }

                            it.additionalInfo.forEach { (name, any) ->
                                when (name) {
                                    AdditionalIfoName.HP -> chip.hp = any as Int
                                    AdditionalIfoName.NAME -> Unit
                                }
                            }

                            this.add(chip)
                        }
                    }
                }
                .toList()
            val margin = with(density) { 72.dp.toPx() } / scale
            val left = canvasSize.width * (1f - 1f / scale) / 2f - offset.x
            val top = canvasSize.height * (1f - 1f / scale) / 2f - offset.y
            val step = cellSize + with(density) { 16.dp.toPx() } / scale
            val columns = ((canvasSize.width / scale - margin) / step).toInt().coerceAtLeast(1)
            newChips.forEachIndexed { index, chip ->
                val slot = chips.size + index
                chip.offset = Offset(left + margin + slot % columns * step, top + margin + slot / columns * step)
            }
            chips = chips + newChips
        }

        finishSelectItemsParams()
    }

    fun startSelectChip() {
        selectViewModel.startSelectChip()
    }

    fun finishSelectItemsParams() {
        selectViewModel.finishSelectItemsParams()
    }

    val createViewModel = CreateViewModel()

    var isNeedOpenItemCreationScreen: Boolean
        get() {
            return createViewModel.isNeedOpenItemCreationScreen
        }
        set(value) {
            createViewModel.isNeedOpenItemCreationScreen = value
        }

    var imgLoadUri: Uri?
        get() {
            return createViewModel.imgLoadUri
        }
        set(value) {
            createViewModel.imgLoadUri = value
        }

    fun setLoadUri(uri: Uri) {
        createViewModel.setLoadUri(uri)
    }

    var imageName: String?
        get() {
            return createViewModel.imageName
        }
        set(value) {
            createViewModel.imageName = value
        }

    val isPickImage: Boolean
        get() {
            return createViewModel.isPickImage
        }

    val isResolveImageSource: Boolean
        get() {
            return createViewModel.isResolveImageSource
        }

    val isFromGallery: Boolean
        get() {
            return createViewModel.isFromGallery
        }

    val isFromInternet: Boolean
        get() {
            return createViewModel.isFromInternet
        }

    fun toggleNeedResolveImageDialog() {
        createViewModel.toggleNeedResolveImageDialog()
    }

    fun cancelResolveOrPickImage() {
        createViewModel.cancelResolveOrPickImage()
    }

    fun imageFromInternet() {
        createViewModel.imageFromInternet()
    }

    fun imageFromGallery() {
        createViewModel.imageFromGallery()
    }

    fun startCreateItem(type: ImageType) {
        createViewModel.startCreateItem(type)
    }

    fun finishCreateItem() {
        createViewModel.finishCreateItem()
    }

    fun deleteFromLoad(deleted: SelectItem) {
        if (loadedSelectItems.any { it.uri == deleted.uri }) {
            loadedSelectItems = loadedSelectItems.filter { it.uri != deleted.uri }
            selectViewModel.fileNames = selectViewModel.fileNames?.filter { it != deleted.id }
            selectViewModel.nextFileIndex = (selectViewModel.nextFileIndex - 1).coerceAtLeast(0)
        }
        if (selectedMapUri == deleted.uri) {
            selectedMapUri = null
            chips = emptyList()
        } else {
            chips = chips.filter { it.uri != deleted.uri }
        }
    }
}
