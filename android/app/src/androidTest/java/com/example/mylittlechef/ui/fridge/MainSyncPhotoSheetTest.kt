// AI-assisted HE photo review regressions, 2026-11-09; manual review pending.
package com.example.mylittlechef.ui.fridge

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mylittlechef.data.local.FridgeRepository
import com.example.mylittlechef.data.remote.*
import com.example.mylittlechef.domain.*
import com.example.mylittlechef.model.Ingredient
import com.example.mylittlechef.ui.fridge.add.AnalyzeScreen
import com.example.mylittlechef.ui.fridge.add.EntrySheet
import com.example.mylittlechef.viewmodel.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.MultipartBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.IOException

class MainSyncPhotoSheetTest {
    @get:Rule val rule = createComposeRule()
    private val files = mutableListOf<File>()
    private val models = mutableListOf<PhotoAnalysisViewModel>()
    private val catalogApi = object : IngredientSupportApi {
        override suspend fun ingredientNames() = IngredientCatalogResponse(listOf("두부", "순두부"))
        override suspend fun ingredientSuggestions(request: IngredientSuggestionRequest) = error("Not used")
        override suspend fun analyze(image: MultipartBody.Part) = error("No live calls")
    }

    @After fun cleanup() {
        rule.runOnIdle { models.forEach { it.cancel() } }
        files.forEach { it.delete() }
    }

    private fun photo(color: Int = Color.GREEN): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("he-synthetic-", ".png", context.cacheDir)
        val bitmap = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        files.add(file)
        return android.net.Uri.fromFile(file).toString()
    }

    private fun result(uris: List<String>, mode: RecognitionMode = RecognitionMode.LIVE): PhotoAnalysis =
        AnalyzeResponse(listOf(IngredientCandidateDto("두부", listOf("흰색 두부 포장"), .4)))
            .toPhotoAnalysis(uris).copy(mode = mode)

    private fun show(fridge: FridgeViewModel = FridgeViewModel(), source: String = photo(),
        onSaved: () -> Unit = {}, onManual: () -> Unit = {}, onRetake: () -> Unit = {},
        compact: Boolean = false, dark: Boolean = false, fontScale: Float = 1f,
        load: suspend (String) -> PhotoAnalysis = { result(listOf(it)) }): PhotoAnalysisViewModel {
        val vm = PhotoAnalysisViewModel(load).also { models.add(it) }
        val catalog = IngredientCatalogViewModel(catalogApi)
        rule.setContent { CompositionLocalProvider(
            LocalDensity provides Density(LocalDensity.current.density, fontScale)
        ) { com.example.mylittlechef.ui.theme.MyLittleChefTheme(darkTheme = dark, dynamicColor = false) {
            Box(if (compact) Modifier.requiredSize(320.dp, 400.dp).testTag("review-viewport") else Modifier) {
            EntrySheet(onClose={},heightFraction=.94f) { AnalyzeScreen(fridge = fridge, onBackClick = {}, onManualClick = onManual,
                onRetakeClick = onRetake, onSaveClick = onSaved, imageUri = source,
                ingredientCatalog = catalog, reviewModel = vm) }
        } } } }
        return vm
    }

    @Test fun repeatedEndScrollKeepsSheetStationary() {
        show { uri ->
            AnalyzeResponse((1..25).map { IngredientCandidateDto("재료$it", listOf("후보$it"), .4) })
                .toPhotoAnalysis(listOf(uri)).copy(mode=RecognitionMode.LIVE)
        }
        rule.onNodeWithTag("review-photo").assertIsDisplayed()
        val sheet=rule.onNodeWithTag("ingredient-entry-sheet")
        val before=sheet.getUnclippedBoundsInRoot()
        repeat(8) {
            rule.onNode(hasScrollAction()).performTouchInput { swipeUp() }
            rule.waitForIdle()
        }
        repeat(8) {
            rule.onNode(hasScrollAction()).performTouchInput { swipeDown() }
            rule.waitForIdle()
        }
        val after=sheet.getUnclippedBoundsInRoot()
        assertEquals(before.top.value,after.top.value,1f)
        assertEquals(before.bottom.value,after.bottom.value,1f)
        rule.onNodeWithTag("confirm-photo-review").assertIsDisplayed().performClick()
        rule.onNodeWithTag("save-reviewed-ingredients").assertIsDisplayed()
    }
}
