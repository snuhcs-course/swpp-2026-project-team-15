// UAT stage 4 assisted by Codex, 2026-11-24; human review pending.
// UAT stage 3 assisted by Codex, 2026-11-24; human review pending.
// Photo-led list and stable scrolling assisted by Codex, 2026-11-19; human review pending.
// HE ingredient/exploration changes assisted by Codex, 2026-11-10; human review pending.
// UI ergonomics and theme changes assisted by Codex, 2026-11-03; human review pending.
// Restored on the YouTube-based dishes with Claude Code (Opus 5.5), 2026-11-20: the list shows the
// server's suggested dishes; search filters received candidates and bookmarks stay on the phone.
// Pull-to-refresh rotates the visible candidate batch. Full-catalogue search, cooking-time labels
// and the batch AI tab still require separate server/data support.

package com.example.mylittlechef.ui.recipe

import com.example.mylittlechef.ui.components.IngredientLoading
import com.example.mylittlechef.ui.components.LoadingTask
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import androidx.activity.compose.BackHandler
import com.example.mylittlechef.ui.help.LocalSectionTour
import com.example.mylittlechef.ui.help.tourAnchor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mylittlechef.R
import com.example.mylittlechef.domain.Dish
import com.example.mylittlechef.ui.theme.NicknameAccent
import com.example.mylittlechef.domain.missingIngredientSummary
import com.example.mylittlechef.viewmodel.DishUiState
import com.example.mylittlechef.viewmodel.DishViewModel
import com.example.mylittlechef.viewmodel.FridgeViewModel

enum class RecipeTab { RECOMMENDED, LIKE }

@Composable
fun RecipeScreen(
    fridge: FridgeViewModel,
    dishes: DishViewModel,
    onDishClick: (Dish) -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    nickname: String = "나"
) {
    val names = fridge.ingredients.map { it.name }
    val tourActive=LocalSectionTour.current?.active == true
    val owner=LocalLifecycleOwner.current
    LaunchedEffect(names,tourActive,owner,active) {
        if(active && !tourActive) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            dishes.onFridgeChanged(names)
            awaitCancellation()
        }
    }
    RecipeContent(dishes, onDishClick, modifier, nickname)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeContent(
    dishes: DishViewModel,
    onDishClick: (Dish) -> Unit,
    modifier: Modifier = Modifier,
    nickname: String = "나",
    previewDishes: List<Dish>? = null
) {
    var savedTab by rememberSaveable { mutableStateOf(RecipeTab.RECOMMENDED) }
    val selectedTab = if (LocalSectionTour.current?.active == true) RecipeTab.RECOMMENDED else savedTab
    var showInfo by remember { mutableStateOf(false) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard=LocalSoftwareKeyboardController.current
    val focusManager=LocalFocusManager.current
    var searchFocused by remember { mutableStateOf(false) }
    val searchActive = searchFocused || searchText.isNotBlank() || query.isNotBlank()
    BackHandler(enabled = searchActive) {
        searchText = ""
        query = ""
        keyboard?.hide()
        focusManager.clearFocus(force = true)
    }
    val search={ keyboard?.hide(); query=searchText }
    val searchBackground = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Color(0xFFF2F2F7)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val snackbar=remember {SnackbarHostState()}
    val pullState=rememberPullToRefreshState()
    val feedback=dishes.refreshFeedback
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbar.showSnackbar(if(query.isNotBlank()) "추천을 다시 불러왔어요." else if(it.changed) "다른 추천을 준비했어요." else "새로 받은 추천이 이전과 같아요.")
            dishes.consumeRefreshFeedback(it.id)
        }
    }
    val state = previewDishes?.let { sample ->
        if (sample.isEmpty()) DishUiState.EmptyFridge else DishUiState.Success(sample, "preview")
    } ?: dishes.state
    val loading=state is DishUiState.Loading
    val error=(state as? DishUiState.Error)?.message
    val visible=when(selectedTab) {
        RecipeTab.RECOMMENDED -> previewDishes ?: dishes.visibleSuggestions(query)
        RecipeTab.LIKE -> dishes.favoriteDishes().filter {
            query.isBlank() || it.name.contains(query.trim(), ignoreCase = true)
        }
    }
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 0.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = NicknameAccent)) { append(nickname) }
                        append(" 님을 위한 레시피")
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = { showInfo = true }, role = Role.Button)
                        .testTag("recipe-info")
                        .semantics { contentDescription = "레시피 안내" },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Icon(
                        painterResource(R.drawable.ic_ui_info),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(searchText,{searchText=it.take(100); if(it.isBlank()) query=""},singleLine=true,
                    placeholder={Text("레시피 검색",style=MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        color=Color(0xFFC7C7CC))},
                    leadingIcon={Icon(
                        painterResource(R.drawable.ic_ui_search),
                        contentDescription=null,
                        modifier=Modifier.padding(start=8.dp).size(20.dp)
                    )},
                    trailingIcon={
                        if (searchActive) IconButton(
                            onClick = { searchText = ""; query = "" },
                            modifier = Modifier.testTag("recipe-search-clear")
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_ui_close),
                                contentDescription = "검색어 지우기",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },shape=RoundedCornerShape(24.dp),
                    modifier=Modifier.fillMaxWidth().padding(horizontal=15.dp)
                        .onFocusChanged { searchFocused = it.isFocused }
                        .testTag("recipe-search").tourAnchor("recipe-browse"),
                    textStyle=MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    colors=OutlinedTextFieldDefaults.colors(
                        focusedContainerColor=Color.Transparent,
                        unfocusedContainerColor=searchBackground,
                        disabledContainerColor=searchBackground,
                        focusedBorderColor=MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor=Color.Transparent,
                        disabledBorderColor=Color.Transparent
                    ),
                    keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={search()}))
            Spacer(Modifier.height(7.dp))
            Column(Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp).horizontalScroll(rememberScrollState())) {
                listOf(RecipeTab.RECOMMENDED to "추천",RecipeTab.LIKE to "즐겨찾기").forEach { (tab,label) ->
                    val selected = selectedTab == tab
                    Column(horizontalAlignment=Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .selectable(selected = selected, role = Role.Tab) { selectedTab = tab }
                                .padding(start = 8.dp, end = 8.dp, bottom = 4.dp)
                                .testTag("recipe-tab-${tab.name}"),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Light
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else Color(0xFFC7C7CC)
                            )
                        }
                        HorizontalDivider(Modifier.width(if(tab==RecipeTab.LIKE) 56.dp else 32.dp),thickness=2.dp,
                            color=if(selected) NicknameAccent else MaterialTheme.colorScheme.background)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f)); RecipeSortDropdown(dishes.sort,dishes::selectSort)
            }
            if(selectedTab==RecipeTab.RECOMMENDED && !loading && dishes.showingPreviousSuggestions)
                Text("이전 목록이에요. 새 조회 결과가 도착하면 바뀌어요.",Modifier.padding(horizontal=20.dp),
                    style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            error?.let { message -> Row(Modifier.padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(message,Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
                TextButton(onClick=dishes::retry) {Text("다시 시도")}
            } }
            if(query.isNotBlank()) Text("현재 목록에서 검색해요.",Modifier.padding(horizontal=20.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(selectedTab==RecipeTab.RECOMMENDED && !loading && dishes.lastHidden!=null) Row(Modifier.padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically) {
                Text("이번 목록에서 숨겼어요.",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                TextButton(onClick=dishes::undoHide) {Text("실행 취소")}
            }
            Box(Modifier.weight(1f).fillMaxWidth().testTag("recipe-list-content")) {
                val results:@Composable BoxScope.()->Unit = {
                    if(selectedTab==RecipeTab.RECOMMENDED && loading) {
                        Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
                            IngredientLoading(LoadingTask.DISHES,
                                Modifier.padding(16.dp).testTag("recipe-list-progress"))
                        }
                    } else if(error==null&&visible.isEmpty()) {
                        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),contentAlignment=Alignment.Center) {
                            Text(when {
                                selectedTab==RecipeTab.LIKE && query.isBlank() -> "즐겨찾기한 레시피가 없어요."
                                query.isNotBlank() -> "검색 조건에 맞는 레시피가 없어요."
                                state is DishUiState.EmptyFridge -> "냉장고에 재료를 넣으면 만들 수 있는 요리를 보여 드려요."
                                state is DishUiState.NoMatch -> "지금 재료로 만들 수 있는 요리를 찾지 못했어요."
                                else -> "검색 조건에 맞는 레시피가 없어요."
                            },Modifier.padding(24.dp).testTag("recipe-empty"),color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        RecipeCardList(dishes,visible,onDishClick,
                            if(selectedTab==RecipeTab.RECOMMENDED) ({dishes.hide(it.id)}) else null,
                            refreshVersion=if(selectedTab==RecipeTab.RECOMMENDED) dishes.refreshVersion else 0L)

                    }
                }
                if(selectedTab==RecipeTab.RECOMMENDED) {
                    PullToRefreshBox(isRefreshing=loading,onRefresh=dishes::refreshSuggestions,state=pullState,
                        modifier=Modifier.fillMaxSize().testTag("recipe-pull-refresh"),
                        indicator={if(!loading) PullToRefreshDefaults.Indicator(
                            state=pullState,isRefreshing=false,modifier=Modifier.align(Alignment.TopCenter))},
                        content=results)
                } else Box(Modifier.fillMaxSize(),content=results)
            }
            }
        }
        SnackbarHost(snackbar,Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
    if(showInfo) AlertDialog(onDismissRequest={showInfo=false},title={Text("레시피 안내")},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("저장된 레시피는 원본 재료와 냉장고를 비교해요. 원본이 없는 요리는 핵심 재료 기준으로 안내해요.")
        Text("카드를 누르면 레시피를 만든 영상과 레시피가 함께 나와요. ‘내 재료로 바꾸기’를 누르면 AI가 레시피를 내 재료에 맞게 고쳐요. 원본은 그대로 남아요.")
        Text("목록 맨 위에서 아래로 당기면 다른 추천을 받아요. 새 후보가 없으면 같은 요리가 나올 수 있어요.")
        Text("재료와 조리법을 직접 확인한 뒤 조리해 주세요.")
        Text("영상은 YouTube에서 가져온 링크예요. 영상은 올린 사람의 것이에요.")
    }},confirmButton={TextButton(onClick={showInfo=false}) {Text("확인")}})
}

@Composable
fun RecipeCardList(dishes:DishViewModel,items:List<Dish>,onDishClick:(Dish)->Unit,onHide:((Dish)->Unit)?=null,refreshVersion:Long=0L) {
    val listState=rememberLazyListState()
    LaunchedEffect(refreshVersion) {if(refreshVersion>0 && items.isNotEmpty()) listState.scrollToItem(0)}
    // After "실행 취소" the card returns where it was, often above the visible part of the list:
    // scroll to it so the user sees it come back (emulator E2E, 2026-11-20).
    val restored=dishes.restored
    LaunchedEffect(restored) {
        val index=restored?.let { r -> items.indexOfFirst { it.id==r.id } } ?: -1
        if(index>=0) listState.animateScrollToItem(index)
    }
    LazyColumn(state=listState,contentPadding=PaddingValues(start=20.dp,end=20.dp,top=10.dp,bottom=88.dp),
        verticalArrangement=Arrangement.spacedBy(18.dp),modifier=Modifier.fillMaxSize().testTag("recipe-list")) {
        items(items,key={it.id}) {dish ->
            Box(Modifier.animateItem(fadeInSpec=tween(160),fadeOutSpec=tween(100))) {
                if(onHide!=null) {
                    val dismiss=rememberSwipeToDismissBoxState(confirmValueChange={value->if(value==SwipeToDismissBoxValue.EndToStart){onHide(dish);true}else false})
                    // The swipe state is saved per dish: after "실행 취소" the card comes back swiped away
                    // unless it is reset when it re-enters the list (found on the emulator, 2026-11-20).
                    LaunchedEffect(dish.id) { if(dismiss.currentValue!=SwipeToDismissBoxValue.Settled) dismiss.reset() }
                    SwipeToDismissBox(dismiss,backgroundContent={Box(Modifier.fillMaxSize().clip(RecipeUiDefaults.CardShape).background(MaterialTheme.colorScheme.errorContainer),contentAlignment=Alignment.CenterEnd){Text("이번 목록에서 숨기기",Modifier.padding(20.dp))}},
                        enableDismissFromStartToEnd=false,modifier=Modifier.clip(RecipeUiDefaults.CardShape)) {RecipeCard(dishes,dish,onDishClick)}
                } else RecipeCard(dishes,dish,onDishClick)
            }
        }
    }
}

@Composable
fun RecipeCard(dishes:DishViewModel,dish:Dish,onDishClick:(Dish)->Unit) {
    val liked=dishes.isFavorite(dish.id)
    val known=dishes.isSuggested(dish.id)
    Surface(Modifier.fillMaxWidth().testTag("recipe-card-${dish.id}").clickable(role=Role.Button,onClickLabel="영상과 레시피 보기"){onDishClick(dish)},
        shape=RecipeUiDefaults.CardShape,
        color=if(MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFFF2F2F7) else MaterialTheme.colorScheme.surfaceVariant) {
        Column {
            Box {
                RecipeImage(dish.name,dish.thumbnailUrl,Modifier.fillMaxWidth().aspectRatio(2f).testTag("recipe-image-${dish.id}"),playMark=true)
                Surface(shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.94f),modifier=Modifier.align(Alignment.TopEnd).padding(10.dp)) {
                    IconButton(onClick={dishes.toggleFavorite(dish)},modifier=Modifier.testTag("recipe-bookmark-${dish.id}")) {
                        Icon(painterResource(if(liked)R.drawable.ic_ui_heart_filled else R.drawable.ic_ui_heart),
                            contentDescription=if(liked)"즐겨찾기 해제" else "즐겨찾기 추가",
                            tint=if(liked) Color(0xFF992626) else MaterialTheme.colorScheme.primary,
                            modifier=Modifier.size(22.dp))
                    }
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 19.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text(dish.name,Modifier.weight(1f),fontSize=18.sp,
                        style=MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.SemiBold),
                        color=MaterialTheme.colorScheme.primary,maxLines=2,overflow=TextOverflow.Ellipsis)
                    if(dish.category.isNotBlank()) {Spacer(Modifier.width(10.dp))
                        Text(dish.category,style=MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),color=MaterialTheme.colorScheme.primary)}
                }
                val missing=dish.missing
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(
                        text = buildAnnotatedString {
                            when {
                                !known -> append("재고 조건을 다시 확인해 주세요")
                                missing.isEmpty() -> {
                                    append(
                                        if (dish.hasRecipe) "부족한 재료가 없어요"
                                        else "핵심 재료가 다 있어요"
                                    )
                                }
                                else -> {
                                    val label =
                                        if (dish.hasRecipe) "부족한 재료" else "부족한 핵심 재료"
                                    val rest = (missing.size - 2).coerceAtLeast(0)

                                    append("$label ${missing.size}개 · ")
                                    withStyle(SpanStyle(color = Color(0xFF992626))) {
                                        append(missing.take(2).joinToString(", "))
                                    }
                                    if (rest > 0) append(" 외 ${rest}개")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("recipe-missing-${dish.id}"),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = if (known && missing.isNotEmpty()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    IconButton(onClick = { onDishClick(dish) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more),
                            contentDescription = "more",
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
