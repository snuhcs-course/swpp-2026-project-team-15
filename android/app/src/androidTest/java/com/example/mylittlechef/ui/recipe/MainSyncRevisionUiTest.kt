// Revision guidance and progressive cooking card shade checks assisted by Codex, 2026-11-24.
package com.example.mylittlechef.ui.recipe
import android.graphics.Bitmap
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mylittlechef.domain.*
import com.example.mylittlechef.viewmodel.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class MainSyncRevisionUiTest {
 @get:Rule val rule=createComposeRule()
 private val dish=Dish("guidance","김치볶음밥","밥",listOf("밥"),listOf("김치"),"","",true)
 private val recipe=DishRecipe("guidance",dish.name,videoTitle=null,videoChannel=null,servings=1,
  ingredients=listOf(RecipeIngredient("밥","1공기",Availability.OWNED),RecipeIngredient("김치",null,Availability.UNAVAILABLE),RecipeIngredient("계란",null,Availability.UNAVAILABLE),RecipeIngredient("소금",null,Availability.ASSUMED)),
  steps=listOf(RecipeStep(1,"재료를 준비해요"),RecipeStep(2,"재료를 볶아요"),RecipeStep(3,"밥을 넣고 마무리해요")),tips=emptyList(),uncertain=emptyList(),captionGaps=false)

 @Test fun ownedAndMissingRecipesBothOfferRevision() {
  var missing by mutableStateOf(false)
  var requests=0
  rule.setContent { MaterialTheme {RecipeDetailScreen(dish,false,
   RecipeUiState.Success(if(missing) recipe else recipe.copy(ingredients=recipe.ingredients.map {it.copy(availability=Availability.OWNED)})),
   null,VideoUiState.Success(emptyList()),null,{},{},{},{requests++},{})} }
  rule.onNodeWithTag("revise-button").performScrollTo().assertIsDisplayed().performClick()
  rule.runOnIdle {assertEquals(1,requests);missing=true}
  rule.onNodeWithTag("revise-button").performScrollTo().assertIsDisplayed().performClick()
  rule.runOnIdle {assertEquals(2,requests)}
 }

 @Test fun emptyFridgeExplainsWhyNoRequestWasMade() {
  var requests=0
  val fridge=FridgeViewModel()
  rule.setContent {MaterialTheme {RecipeDetailScreen(dish,false,RecipeUiState.Success(recipe),null,
   VideoUiState.Success(emptyList()),fridge,{},{},{},{requests++},{})}}
  rule.onNodeWithTag("revise-button").performScrollTo().performClick()
  rule.onNodeWithText("냉장고에 재료를 먼저 등록해 주세요.").assertIsDisplayed()
  rule.runOnIdle {assertEquals(0,requests)}
 }
}
