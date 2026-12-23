package com.owl.map

import android.net.Uri
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import com.owl.map.ui.common.model.UiViewModel
import com.owl.map.ui.drawer.component.ImageDrawer
import com.owl.map.ui.selectItem.model.SelectItem
import org.junit.Rule
import org.junit.Test

class ChipSelectionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun selectedTokenAppearsOnMap() {
        val model = UiViewModel()
        model.selectedMapUri = Uri.parse("file:///missing-map")
        val token = SelectItem("hero", "hero", Uri.parse("file:///missing-token"))
        token.isSelected = true
        model.startSelectChip()
        model.loadedSelectItems = listOf(token)
        model.itemsSelected(Density(1f))

        composeRule.setContent { ImageDrawer(model) }
        composeRule.onNodeWithText("hero").assertExists()
    }
}
