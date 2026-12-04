// Alpha test regression, assisted by Codex.
package com.example.mylittlechef.ui.recipe

import android.graphics.Bitmap
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mylittlechef.data.remote.*
import com.example.mylittlechef.domain.Dish
import com.example.mylittlechef.model.Ingredient
import com.example.mylittlechef.ui.theme.MyLittleChefTheme
import com.example.mylittlechef.viewmodel.*
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AlphaMushroomFlowTest {
    @get:Rule val rule = createComposeRule()

    @Test fun missingMushroomFromCardThroughCookingConfirmation() {
        val id = "mushroom-fried-rice"
        val inventory = listOf("밥", "대파")
        val title = "버섯볶음밥"
        val card = DishDto(id, title, "볶음밥", inventory, listOf("버섯"),
            reason = null, keywords = null, searchUrl = null, hasRecipe = true)
        val source = SourceRecipeDto(
            dishId = id, video = null, servings = null,
            ingredients = (inventory + listOf("버섯", "소금")).map { RecipeIngredientDto(it, null, "secondary") },
            steps = listOf(RecipeStepDto(1, "버섯과 대파를 볶고 밥을 섞어요.")),
            tips = emptyList(), uncertain = emptyList(), captionGaps = false
        )
        var revisionRequests = 0
        val api = object : DishApi, DishRecipeApi {
            override suspend fun dishes() = DishCatalogResponse(emptyList(), 0)
            override suspend fun videos(request: DishVideosRequest) = DishVideosResponse(emptyList())
            override suspend fun suggest(request: DishSuggestRequest): DishSuggestResponse {
                assertEquals(inventory.toSet(), request.ingredients.toSet())
                return DishSuggestResponse("mock", listOf(card))
            }
            override suspend fun recipe(request: RecipeViewRequest): RecipeViewResponse {
                assertEquals(id, request.dishId)
                assertEquals(inventory.toSet(), request.ingredients.toSet())
                return RecipeViewResponse(id, title, source, listOf("owned", "owned", "unavailable", "assumed"))
            }
            override suspend fun revise(request: ReviseRequest): ReviseResponse {
                assertEquals(id, request.dishId)
                assertEquals(inventory.toSet(), request.ingredients.toSet())
                revisionRequests++
                return ReviseResponse("refused", id, null, emptyList(), "버섯이 필요해요.", null)
            }
        }
        val vm = DishViewModel(api, debounceMillis = 0, recipeApi = api)
        val fridge = FridgeViewModel().apply { addIngredients(inventory.map(::Ingredient)) }
        rule.setContent {
            var selected by remember { mutableStateOf<Dish?>(null) }
            MyLittleChefTheme {
                val dish = selected
                if (dish == null) RecipeScreen(fridge, vm, onDishClick = { selected = it })
                else {
                    LaunchedEffect(dish.id) { vm.recipes.requestRecipe(dish.id) }
                    RecipeDetailScreen(dish, false, vm.recipes.recipeState(id), vm.recipes.reviseState(id),
                        VideoUiState.Success(emptyList()), fridge, { selected = null }, {}, {},
                        { vm.recipes.requestRevision(id) }, {})
                }
            }
        }
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("recipe-card-$id").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("recipe-missing-$id", true).assertTextEquals("부족한 재료 1개 · 버섯")
        capture("card")
        rule.onNodeWithTag("recipe-card-$id").performClick()
        rule.onNodeWithText("버섯 · 부족", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        capture("detail")
        rule.onNodeWithTag("start-cooking").performScrollTo().performClick()
        rule.onNodeWithText("부족한 재료가 있어요").assertIsDisplayed()
        rule.onNodeWithText("버섯").assertIsDisplayed()
        rule.onNodeWithTag("cooking-mode").assertDoesNotExist()
        capture("start")
        rule.onNodeWithTag("cancel-missing-cooking").performClick()
        rule.onNodeWithTag("revise-button").performScrollTo().performClick()
        rule.onNodeWithTag("revise-refused").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("start-cooking").performScrollTo().performClick()
        rule.onNodeWithTag("cooking-show-ai").performClick()
        rule.onNodeWithTag("revise-refused").performScrollTo().assertIsDisplayed()
        rule.runOnIdle {
            assertEquals(1, revisionRequests)
            assertEquals(inventory, fridge.ingredients.map { it.name })
        }
    }

    private fun capture(screen: String) {
        val inst = InstrumentationRegistry.getInstrumentation()
        if (InstrumentationRegistry.getArguments().getString("captureMushroom") != "true") return
        inst.uiAutomation.waitForIdle(150, 3000)
        File(inst.targetContext.cacheDir, "alpha-mushroom-$screen.png").outputStream().use {
            requireNotNull(inst.uiAutomation.takeScreenshot()).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
