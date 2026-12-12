// Alpha feedback cases, Codex-assisted.
package com.example.mylittlechef.domain

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class AlphaPresentationTest {
    private val catalog = IngredientPresentationCatalog.fromCsv(File("src/main/assets/ingredient_presentation.csv").readText())

    @Test fun typedNamesUseTheReviewedCategory() {
        val examples = mapOf(
            "meat" to listOf("삼겹살", "다진 소고기", "닭날개", "냉동 닭고기"),
            "seasonings" to listOf("토마토 소스", "스리라차 소스", "스리라챠"),
            "fruit" to listOf("냉동배리", "냉동 베리", "수박"),
            "grains" to listOf("캔 옥수수", "통조림 옥수수", "옥수수통조림"),
            "other" to listOf("수박향 비누")
        )
        examples.forEach { (category, names) ->
            names.forEach { assertEquals(it, category, catalog.appearanceFor(it).categoryKey) }
        }
    }
}
