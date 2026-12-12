// UAT stage 2 assisted by Codex, 2026-11-24; human review pending.
// UAT stage 1 assisted by Codex, 2026-11-24; human review pending.
// UX2 layout/lifecycle changes assisted by Codex, 2026-11-19; human review pending.
// Photo-led fridge UI assisted by Codex, 2026-11-19; human review pending.
// Multi-selection fridge actions assisted by Codex, 2026-11-03; human review pending.
// AI-generated initial fridge-screen scaffold with Claude chat (Sonnet 5.5), 2026-10-04; adapted and reviewed by Ahyoon Choi.
package com.example.mylittlechef.ui.fridge

import com.example.mylittlechef.ui.help.tourAnchor
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mylittlechef.R
import com.example.mylittlechef.data.local.IngredientPresentationProvider
import com.example.mylittlechef.domain.FridgeSortType
import com.example.mylittlechef.domain.IngredientPresentationCatalog
import com.example.mylittlechef.domain.sortFridgeIngredients
import com.example.mylittlechef.model.Ingredient
import com.example.mylittlechef.ui.fridge.components.FridgeShelves
import com.example.mylittlechef.ui.theme.NicknameAccent
import com.example.mylittlechef.viewmodel.FridgeViewModel
import com.example.mylittlechef.viewmodel.IngredientSuggestionViewModel
import com.example.mylittlechef.viewmodel.UserViewModel
import kotlin.math.ceil
import com.example.mylittlechef.viewmodel.DishViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FridgeScreen(
    user: UserViewModel,
    fridge: FridgeViewModel,
    onAddIngredientClick: () -> Unit,
    modifier: Modifier = Modifier,
    ingredientSuggestions: IngredientSuggestionViewModel? = null,
    onManualAddClick: () -> Unit = onAddIngredientClick,
    transient: FridgeTransientState = rememberFridgeTransientState(),
    dishes: DishViewModel? = null,
    onRecipeClick: (String) -> Unit = {}
) {
    val context = LocalContext.current.applicationContext
    val appearanceCatalog = remember(context) { IngredientPresentationProvider.get(context) }
    var showSuggestions by transient::showSuggestions
    LaunchedEffect(showSuggestions, fridge.ingredients) {
        if (showSuggestions) ingredientSuggestions?.refresh(fridge.ingredients)
    }
    LaunchedEffect(transient.ingredientRecipes,fridge.ingredients) {
        transient.ingredientRecipes?.let { name ->
            if(fridge.ingredients.none {it.name==name}) transient.ingredientRecipes=null
            else dishes?.onFridgeChanged(fridge.ingredients.map {it.name})
        }
    }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(fridge.removalError) {
        fridge.removalError?.let { message ->
            snackbar.showSnackbar(message, actionLabel = "확인", duration = SnackbarDuration.Long)
            fridge.dismissRemovalError()
        }
    }
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
        FridgeContent(
            modifier = Modifier.weight(1f),
            nickname = user.nickname,
            ingredients = fridge.ingredients,
            transient = transient,
            controlsEnabled = !fridge.isSavingSuggestion && fridge.removingIngredient == null && !fridge.isRemovingIngredients && !fridge.isSavingPantry && !fridge.isRestoringIngredients,
            onRemoveIngredients = fridge::removeIngredients,
            onAddIngredientClick = onAddIngredientClick,
            onManualAddClick = onManualAddClick,
            onSuggestionsClick = { transient.ingredientRecipes=null;showSuggestions = true },
            onIngredientClick = { name -> showSuggestions=false;transient.ingredientRecipes=name },
            appearanceCatalog = appearanceCatalog
        )
        if (!showSuggestions) AdditionFeedback(fridge, Modifier.padding(12.dp))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        fridge.pendingRemoval?.takeIf { fridge.additionNotice == null }?.let { receipt ->
            Snackbar(
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 88.dp)
                    .testTag("fridge-undo"),
                actionOnNewLine = true,
                action = {
                    TextButton(onClick = { fridge.undoRemoval(receipt.id) },
                        enabled = !fridge.isRestoringIngredients && !fridge.isRemovingIngredients && !fridge.isSavingPantry,
                        modifier = Modifier.testTag("undo-fridge-removal")) {
                        Text(if (fridge.isRestoringIngredients) "복구 중" else "실행 취소",
                            color = MaterialTheme.colorScheme.inversePrimary)
                    }
                },
                dismissAction = {
                    TextButton(onClick = { fridge.dismissUndo(receipt.id) }, enabled = !fridge.isRestoringIngredients) {
                        Text("닫기", color = MaterialTheme.colorScheme.inverseOnSurface)
                    }
                }
            ) { Text(fridge.undoError ?: "재료 ${receipt.items.size}개를 삭제했어요") }
        }
    }
    transient.ingredientRecipes?.let { name ->
        if(dishes!=null) ModalBottomSheet(onDismissRequest={transient.ingredientRecipes=null},
            sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            IngredientRecipeSheet(name,dishes) {dish -> transient.ingredientRecipes=null;onRecipeClick(dish.id)}
        }
    }
    if (showSuggestions && ingredientSuggestions != null) {
        ModalBottomSheet(
            onDismissRequest = { showSuggestions = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max=600.dp)) {
            Box(Modifier.weight(1f, fill=false)) { IngredientSuggestionSheet(
                ingredientSuggestions,
                onRetry = { ingredientSuggestions.refresh(fridge.ingredients) },
                onAdd = fridge::addSuggested,
                ownedNames=fridge.ingredients.map {it.name}.toSet(), saving=fridge.isSavingSuggestion
            ) }
            AdditionFeedback(fridge, Modifier.fillMaxWidth().padding(12.dp))
            }
        }
    }
}

@Composable
private fun FridgeContent(
    nickname: String,
    ingredients: List<Ingredient>,
    controlsEnabled: Boolean,
    onRemoveIngredients: (Set<String>, () -> Unit) -> Unit,
    onAddIngredientClick: () -> Unit,
    onManualAddClick: () -> Unit,
    onSuggestionsClick: () -> Unit,
    onIngredientClick: (String) -> Unit,
    appearanceCatalog: IngredientPresentationCatalog,
    transient: FridgeTransientState,
    modifier: Modifier = Modifier
) {
    var selecting by transient::selecting
    var selectedNames by transient::selectedNames
    var confirming by transient::confirming
    var sortType by rememberSaveable { mutableStateOf(FridgeSortType.CATEGORY) }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = ingredients.map { it.name }.filter { it in selectedNames }
    val displayedIngredients = remember(ingredients, sortType, appearanceCatalog) {
        sortFridgeIngredients(ingredients, sortType, appearanceCatalog)
    }
    LaunchedEffect(sortType, ingredients) {
        if(sortType != FridgeSortType.CATEGORY || ingredients.none { appearanceCatalog.appearanceFor(it.name).category.key == categoryFilter }) categoryFilter=null
    }
    fun cancelSelection() {
        selecting = false
        selectedNames = emptyList()
        confirming = false
    }
    LaunchedEffect(ingredients) {
        selectedNames = selectedNames.filter { name -> ingredients.any { it.name == name } }
        if (ingredients.isEmpty()) cancelSelection()
        if (selectedNames.isEmpty()) confirming = false
    }
    BackHandler(enabled = selecting && !confirming) { if (controlsEnabled) cancelSelection() }
    val controlBorderColor = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Color(0xFFC7C7CC)
    } else {
        Color(0xFF8E8E93)
    }
    val headerActionShadowColor = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Color.Black.copy(alpha = 0.28f)
    } else {
        Color.White.copy(alpha = 0.26f)
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 0.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).heightIn(min = 48.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = NicknameAccent)) { append(nickname) }
                        append(" 님의 냉장고")
                    },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!selecting) Box(
                        modifier = Modifier
                            .size(width = 68.dp, height = 28.dp)
                            .shadow(
                                elevation = 3.dp,
                                shape = RoundedCornerShape(12.dp),
                                ambientColor = headerActionShadowColor,
                                spotColor = headerActionShadowColor
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable(enabled = controlsEnabled, role = Role.Button, onClick = onSuggestionsClick)
                            .testTag("ingredient-suggestions"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "재료 추천",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraLight,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 28.dp)
                        .shadow(
                            elevation = 3.dp,
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = headerActionShadowColor,
                            spotColor = headerActionShadowColor
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable(
                            enabled = controlsEnabled && ingredients.isNotEmpty(),
                            role = Role.Button,
                            onClick = {
                                if (selecting) cancelSelection()
                                else { selectedNames = emptyList(); selecting = true }
                            }
                        )
                        .testTag("manage-fridge")
                        .tourAnchor("fridge-manage"),
                    contentAlignment = Alignment.Center
                ) {
                    val manageTextColor = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
                        Color(0xFF000000)
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    }
                    Text(
                        if(selecting) "완료" else "관리",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraLight,
                        color = manageTextColor
                    )
                }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment=Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                FridgeSortDropdown(selected = sortType, onSelected = { sortType = it })
            }
            Column(Modifier.weight(1f).fillMaxWidth()) {
                val categories = ingredients.map { appearanceCatalog.appearanceFor(it.name).category }.distinct()
                if (categories.isNotEmpty() && sortType == FridgeSortType.CATEGORY) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FridgeCategoryChip(label = "전체", selected = categoryFilter == null, onClick = { categoryFilter = null })
                    categories.forEach { category ->
                        FridgeCategoryChip(
                            label = category.label,
                            selected = categoryFilter == category.key,
                            onClick = { categoryFilter = if (categoryFilter == category.key) null else category.key },
                            modifier = Modifier.testTag("fridge-category-" + category.key)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val areaHeight = maxHeight
                    val shelfHeight = 72.dp
                    val itemHeight = 44.dp
                    val visibleShelfCount = ceil(areaHeight.value / (shelfHeight.value + 1f)).toInt().coerceAtLeast(1)
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        val contentBackground = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
                            Color(0xFFF2F2F7)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                        Box(
                            Modifier.fillMaxWidth()
                                .heightIn(min = areaHeight)
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(contentBackground)
                        ) {
                            FridgeShelves(
                                ingredients = displayedIngredients.filter { categoryFilter == null || appearanceCatalog.appearanceFor(it.name).category.key == categoryFilter },
                                catalog = appearanceCatalog,
                                minShelves = visibleShelfCount,
                                shelfHeight = shelfHeight,
                                itemHeight = itemHeight,
                                lineColor = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
                                    Color(0xFFC7C7CC)
                                } else {
                                    Color(0xFF48484A)
                                },
                                groupedByCategory = sortType == FridgeSortType.CATEGORY,
                                managing = selecting,
                                selectedNames = selected.toSet(),
                                onIngredientClick = onIngredientClick,
                                onSelectionChange = { selectedNames = it.toList() },
                                controlsEnabled = controlsEnabled,
                                onRemoveIngredient = { name ->
                                    selectedNames = if (name in selectedNames) selectedNames - name else selectedNames + name
                                },
                                onLongPressIngredient = { name ->
                                    if (!selecting) {
                                        selecting = true
                                        selectedNames = listOf(name)
                                    } else if (name !in selectedNames) selectedNames = selectedNames + name
                                },
                                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
                            )
                            if (ingredients.isEmpty()) {
                                Text("냉장고가 비었어요", Modifier.align(Alignment.TopCenter).padding(top = 35.dp),
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            if (selecting) {
                // Keep a stable tail row so entering management does not shift the grid.
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(min = 48.dp).testTag("fridge-selection-summary"),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${selected.size}개 선택", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { selectedNames = ingredients.map { it.name } }, enabled = controlsEnabled) {
                        Text("전체 선택")
                    }
                }
            }
            if (!selecting) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).tourAnchor("fridge-add").padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onAddIngredientClick, enabled = controlsEnabled,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("fridge-photo-add"),
                        shape=RoundedCornerShape(13.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                        colors=ButtonDefaults.buttonColors(containerColor=NicknameAccent,contentColor=MaterialTheme.colorScheme.onPrimary)) {
                        Icon(painterResource(R.drawable.ic_camera), contentDescription = null,
                            modifier = Modifier.size(24.dp).testTag("photo-action-icon"))
                        Spacer(Modifier.width(6.dp)); Text("사진 추가", style=MaterialTheme.typography.labelMedium.copy(fontSize=16.sp,fontWeight=FontWeight.SemiBold))
                    }
                    OutlinedButton(onClick = onManualAddClick, enabled = controlsEnabled,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("fridge-manual-add"),
                        shape=RoundedCornerShape(13.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                        border=BorderStroke(1.dp, controlBorderColor),
                        colors=ButtonDefaults.outlinedButtonColors(containerColor=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.primary)) {
                        Icon(painterResource(R.drawable.ic_edit), contentDescription = null,
                            modifier = Modifier.size(24.dp).testTag("manual-action-icon"))
                        Spacer(Modifier.width(6.dp)); Text("직접 입력", style=MaterialTheme.typography.labelMedium.copy(fontSize=16.sp,fontWeight=FontWeight.SemiBold))
                    }
                }
            }            else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick=::cancelSelection,enabled=controlsEnabled,shape=RoundedCornerShape(13.dp),modifier=Modifier.weight(1f).heightIn(min=52.dp)) {Text("취소")}
                    Button(onClick={confirming=true},enabled=controlsEnabled&&selected.isNotEmpty(),shape=RoundedCornerShape(13.dp),
                        colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error),
                        modifier=Modifier.weight(2f).heightIn(min=52.dp).testTag("delete-selected-ingredients")) {
                        Text(if(controlsEnabled) "${selected.size}개 삭제" else "재료를 삭제하고 있어요",style=MaterialTheme.typography.labelMedium)
                    }
                }
            }

        }
    }
    if (confirming && selected.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { if (controlsEnabled) confirming = false },
            title = { Text("선택한 재료 ${selected.size}개 삭제") },
            text = {
                Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    Text(selected.joinToString(", "))
                    Spacer(Modifier.height(12.dp))
                    Text("냉장고에서 선택한 재료를 삭제할까요?")
                }
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.testTag("confirm-ingredient-delete"),
                    enabled = controlsEnabled,
                    onClick = {
                        confirming = false
                        onRemoveIngredients(selected.toSet(), ::cancelSelection)
                    }
                ) { Text("삭제") }
            },
            dismissButton = {
                TextButton(modifier = Modifier.testTag("cancel-ingredient-delete"),
                    enabled = controlsEnabled, onClick = { confirming = false }) { Text("취소") }
            }
        )
    }
}

@Composable
private fun FridgeCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedBackground = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Color(0xFFF2F2F7)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 32.dp)
            .selectable(selected = selected, role = Role.Checkbox, onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = if (selected) selectedBackground else Color.Transparent
    ) {
        Box(
            modifier = Modifier.defaultMinSize(minHeight = 32.dp).padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
