// Alpha tour regression assisted by Codex, 2026-12-04.
package com.example.mylittlechef.ui.recipe
import androidx.compose.foundation.layout.*
import com.example.mylittlechef.ui.theme.MyLittleChefTheme
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mylittlechef.data.local.*
import com.example.mylittlechef.data.remote.*
import com.example.mylittlechef.domain.*
import com.example.mylittlechef.model.Ingredient
import com.example.mylittlechef.navigation.MainScreen
import com.example.mylittlechef.viewmodel.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class AlphaTourAlignmentTest {
 @get:Rule val rule=createComposeRule()
 @Test fun allTargetsMatchTheirControlsOnFirstUseAndReplay() {
  val file=File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,"uat-tour-${UUID.randomUUID()}.preferences_pb")
  val job=SupervisorJob()
  val tour=SectionTourRepository(PreferenceDataStoreFactory.create(scope=CoroutineScope(Dispatchers.IO+job),produceFile={file}))
  var calls=0;var actions=0
  val api=object:DishApi {
   override suspend fun dishes()=DishCatalogResponse(emptyList(),0)
   override suspend fun videos(request:DishVideosRequest)=DishVideosResponse(emptyList())
   override suspend fun suggest(request:DishSuggestRequest):DishSuggestResponse {calls++;return DishSuggestResponse("mock",emptyList())}
  }
  val dishes=DishViewModel(api,debounceMillis=0)
  val user=UserViewModel().apply {completeOnboarding()}
  val fridge=FridgeViewModel().apply {addIngredients(listOf(Ingredient("밥")))}
  rule.setContent {
   val density=LocalDensity.current
   CompositionLocalProvider(LocalDensity provides Density(density.density,1.5f)) {
    MyLittleChefTheme(darkTheme=false,dynamicColor=false) {Box(Modifier.requiredSize(360.dp,640.dp).testTag("alpha-viewport")) {
     MainScreen(user,fridge,{actions++},{actions++},{actions++},{actions++},dishViewModel=dishes,tourStore=tour)
    }}
   }
  }

  val tags = listOf("fridge-photo-add", "manage-fridge", "recipe-search", "profile-pantry-row")
  val texts = listOf("재료를 직접 입력하거나 사진으로 추가해요. 사진으로 찾은 재료는 확인한 뒤 저장해요.",
      "관리를 눌러 정리할 재료를 선택해요. 여러 개를 한 번에 삭제할 수 있어요.",
      "찾고 싶은 요리 이름을 입력해요.", "집에 있는 기본 재료와 조미료는 여기서 다시 선택해요.")
  fun bounds(tag:String) = rule.onNodeWithTag(tag,true).fetchSemanticsNode().boundsInRoot
  try {
   repeat(2) { pass ->
    if (pass == 1) {
     rule.onNodeWithContentDescription("내 정보",useUnmergedTree=true).performClick()
     rule.onNodeWithText("사용 안내").performScrollTo().performClick()
    }
    tags.forEachIndexed { index, tag ->
     rule.waitUntil(10000) {rule.onAllNodesWithText(texts[index],useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
     val spot=bounds("tour-highlight")
     val control=bounds(tag)
     val right=if(index==0) bounds("fridge-manual-add").right else control.right
     listOf(spot.left to control.left,spot.right to right,spot.top to control.top,spot.bottom to control.bottom)
         .forEach { (actual,expected) -> assertEquals("step ${index+1}",expected,actual,2f) }
     val card = bounds("tour-callout")
     assertFalse(spot.overlaps(card))
     if (index == 3) {
      assertEquals(card.left, spot.left, 1f)
      assertEquals(card.right, spot.right, 1f)
      val label = rule.onNodeWithText("기본 재료·조미료", useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
      val cardTitle = rule.onNodeWithText("기본 재료·조미료 설정", useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
      assertEquals(cardTitle.left, label.left, 1f)
     }
     val next=rule.onNodeWithTag("next-section-tour")
     next.performScrollTo().assertIsDisplayed()
     if(pass==0) {
      val inst=InstrumentationRegistry.getInstrumentation()
      inst.uiAutomation.waitForIdle(350, 4000)
      androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().waitForIdleSync()
      val bitmap=rule.onNodeWithTag("alpha-viewport",true).captureToImage().asAndroidBitmap()
      File(inst.targetContext.cacheDir,"alpha-step-${index+1}.png").outputStream().use {
        bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
      }

     }
     next.performClick()
    }
    rule.waitUntil(10000) {rule.onAllNodesWithTag("section-tour").fetchSemanticsNodes().isEmpty()}
   }
   rule.runOnIdle {assertEquals(0,calls);assertEquals(0,actions);assertEquals(listOf("밥"),fridge.ingredients.map {it.name})}
  } finally {runBlocking {job.cancelAndJoin()};file.delete()}
 }
}
