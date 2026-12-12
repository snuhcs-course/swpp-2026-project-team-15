// UAT stage 2 assisted by Codex, 2026-11-24; human review pending.
// UX2 layout/lifecycle changes assisted by Codex, 2026-11-19; human review pending.
// Photo-led tiles assisted by Codex, 2026-11-19; human review pending.
// Atomic multi-selection deletion assisted by Codex, 2026-11-03; human review pending.
// Fridge presentation/sorting and arrival-order updates assisted by Codex, 2026-11-02; human review pending.
// AI-generated initial fridge-layout scaffold with Claude chat (Sonnet 5.5), 2026-10-04; adapted and reviewed by Ahyoon Choi.
package com.example.mylittlechef.ui.fridge.components

import com.example.mylittlechef.ui.components.DragSelectionGroup
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.example.mylittlechef.domain.IngredientPresentationCatalog
import com.example.mylittlechef.model.Ingredient

@Composable
fun FridgeShelves(
    ingredients: List<Ingredient>,
    modifier: Modifier = Modifier,
    minShelves: Int = 5,
    shelfHeight: Dp = 72.dp,
    itemHeight: Dp = 44.dp,
    lineColor: Color = MaterialTheme.colorScheme.outlineVariant,
    managing: Boolean = false,
    controlsEnabled: Boolean = true,
    onRemoveIngredient: (String) -> Unit = {},
    catalog: IngredientPresentationCatalog? = null,
    groupedByCategory: Boolean = false,
    selectedNames: Set<String> = emptySet(),
    onLongPressIngredient: (String) -> Unit = onRemoveIngredient,
    onSelectionChange: (Set<String>) -> Unit = {},
    onIngredientClick: (String) -> Unit = {}
) {
    DragSelectionGroup(selectedNames, onSelectionChange, modifier, enabled=controlsEnabled, onStart=onLongPressIngredient) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val labelStyle = MaterialTheme.typography.labelMedium
            val fixedItemWidth = 68.dp // 36dp icon + 32dp horizontal padding; no icon-label gap
            val maxLabelWidth = (maxWidth - fixedItemWidth).coerceAtLeast(0.dp)
            val maxLabelWidthPx = with(density) { maxLabelWidth.toPx() }
            val measuredItems = ingredients.map { ingredient ->
                val naturalLabelWidth = textMeasurer.measure(
                    text = ingredient.name,
                    style = labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                ).size.width.toFloat()
                val labelWidth = with(density) { minOf(naturalLabelWidth, maxLabelWidthPx).toDp() }
                ingredient to (fixedItemWidth + labelWidth).coerceAtMost(maxWidth)
            }

            val rows = mutableListOf<MutableList<Pair<Ingredient, Dp>>>()
            var currentRow = mutableListOf<Pair<Ingredient, Dp>>()
            var currentWidth = 0.dp
            measuredItems.forEach { item ->
                val itemWidth = item.second
                val widthWithGap = if (currentRow.isEmpty()) itemWidth else currentWidth + 8.dp + itemWidth
                if (currentRow.isNotEmpty() && widthWithGap > maxWidth) {
                    rows += currentRow
                    currentRow = mutableListOf()
                    currentWidth = 0.dp
                }
                if (currentRow.isNotEmpty()) currentWidth += 8.dp
                currentRow += item
                currentWidth += itemWidth
            }
            if (currentRow.isNotEmpty()) rows += currentRow

            val shelfCount = maxOf(rows.size, minShelves)
            Column(Modifier.fillMaxWidth()) {
                repeat(shelfCount) { index ->
                    Row(
                        Modifier.fillMaxWidth().height(shelfHeight),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rows.getOrNull(index).orEmpty().forEach { (ingredient, itemWidth) ->
                            key(ingredient.name) {
                                InventoryIngredientItem(
                                    ingredient = ingredient,
                                    managing = managing,
                                    enabled = controlsEnabled,
                                    onRemoveRequest = { onRemoveIngredient(ingredient.name) },
                                    onLongPress = { onLongPressIngredient(ingredient.name) },
                                    onIngredientClick = { onIngredientClick(ingredient.name) },
                                    selected = ingredient.name in selectedNames,
                                    appearance = catalog?.appearanceFor(ingredient.name),
                                    modifier = Modifier.width(itemWidth).height(itemHeight)
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(),
                        color = lineColor,
                        thickness = 1.dp
                    )
                }
            }
        }
    }
}
