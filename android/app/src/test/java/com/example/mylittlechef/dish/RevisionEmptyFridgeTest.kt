// Codex-assisted regression, 2026-12-02.
package com.example.mylittlechef.dish
import com.example.mylittlechef.data.remote.*
import com.example.mylittlechef.viewmodel.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
class RevisionEmptyFridgeTest {
 @Test fun emptyFridgeDoesNotCallServer() = runTest {
  var calls=0
  val api=object: DishRecipeApi {
   override suspend fun recipe(request: RecipeViewRequest): RecipeViewResponse = error("unused")
   override suspend fun revise(request: ReviseRequest): ReviseResponse {calls++;error("must not call")}
  }
  val session=DishRecipeSession(api,this){emptyList()}
  session.requestRevision("test")
  assertEquals(0,calls)
  assertNull(session.reviseState("test"))
 }
}
