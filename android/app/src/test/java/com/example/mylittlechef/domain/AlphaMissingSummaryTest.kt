// Alpha feedback regression, assisted by Codex.
package com.example.mylittlechef.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AlphaMissingSummaryTest {
    @Test fun mushroomRemainsVisibleWhenCardAndCookingPromptShortenTheList() {
        val gaps = listOf("양파", "당근", "피망", "버섯")
        assertEquals("버섯, 양파 외 2개", missingIngredientSummary("버섯볶음밥", gaps, 2))
        assertEquals("버섯, 양파, 당근 외 1개", missingIngredientSummary("버섯볶음밥", gaps, 3))
        assertEquals("양파, 당근, 피망, 버섯", missingIngredientSummary("버섯볶음밥", gaps, 4))
    }
}
