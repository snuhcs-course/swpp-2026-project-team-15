package com.example.mylittlechef.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.tooling.preview.Preview
import com.example.mylittlechef.model.Ingredient
import com.example.mylittlechef.domain.Dish
import com.example.mylittlechef.domain.DishSort
import com.example.mylittlechef.domain.FridgeSortType
import com.example.mylittlechef.ui.fridge.FridgeSortDropdown
import com.example.mylittlechef.ui.fridge.FridgeScreen
import com.example.mylittlechef.ui.onboarding.OnboardingDone
import com.example.mylittlechef.ui.onboarding.OnboardingNickname
import com.example.mylittlechef.ui.onboarding.OnboardingPantry
import com.example.mylittlechef.ui.profile.ProfileScreen
import com.example.mylittlechef.ui.recipe.RecipeContent
import com.example.mylittlechef.ui.recipe.RecipeSortDropdown
import com.example.mylittlechef.ui.theme.MyLittleChefTheme
import androidx.compose.material3.MaterialTheme
import com.example.mylittlechef.navigation.BottomTab
import com.example.mylittlechef.navigation.MainBottomNavigation
import com.example.mylittlechef.navigation.Routes
import com.example.mylittlechef.viewmodel.DishViewModel
import com.example.mylittlechef.viewmodel.FridgeViewModel
import com.example.mylittlechef.viewmodel.UserViewModel

/** A single place to preview the onboarding steps and the three main tabs. */
@Composable
private fun PreviewFrame(content: @Composable () -> Unit) {
    MyLittleChefTheme(content = content)
}

@Preview(name = "Onboarding · nickname", showBackground = true, showSystemUi = true)
@Composable
private fun OnboardingNicknamePreview() = PreviewFrame {
    OnboardingNickname(user = remember { UserViewModel() }, onNext = {})
}

@Preview(name = "Onboarding · pantry", showBackground = true, showSystemUi = true)
@Composable
private fun OnboardingPantryPreview() = PreviewFrame {
    OnboardingPantry(
        selected = listOf("간장", "소금", "식용유"),
        onSelectedChange = {},
        onNext = {},
        onBack = {}
    )
}

@Preview(name = "Onboarding · ready", showBackground = true, showSystemUi = true)
@Composable
private fun OnboardingDonePreview() = PreviewFrame {
    OnboardingDone(user = remember { UserViewModel(nickname = "요리") }, onNext = {})
}

@Preview(name = "Fridge · default", showBackground = true, showSystemUi = true)
@Composable
private fun FridgeScreenPreview() = MainTabPreview(BottomTab.FRIDGE)

@Preview(name = "Fridge · empty", showBackground = true, showSystemUi = true)
@Composable
private fun FridgeEmptyScreenPreview() = MainTabPreview(BottomTab.FRIDGE, fridgeEmpty = true)

@Preview(name = "Recipe · empty", showBackground = true, showSystemUi = true)
@Composable
private fun RecipeEmptyScreenPreview() = MainTabPreview(BottomTab.RECIPE, recipeDishes = emptyList())

@Preview(name = "Recipe · sample card", showBackground = true, showSystemUi = true)
@Composable
private fun RecipeSampleScreenPreview() = MainTabPreview(
    BottomTab.RECIPE,
    recipeDishes = listOf(
        Dish(
            id = "preview-kimchi-fried-rice",
            name = "김치볶음밥",
            category = "한식",
            have = listOf("김치", "밥", "대파"),
            missing = listOf("달걀"),
            reason = "냉장고 재료를 활용한 한 끼예요.",
            searchUrl = "",
            hasRecipe = true
        )
    )
)

@Preview(name = "Recipe · sample card dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, showSystemUi = true)
@Composable
private fun RecipeSampleDarkScreenPreview() = RecipeSampleScreenPreview()

@Preview(name = "Fridge sort popup", showBackground = true, showSystemUi = true)
@Composable
private fun FridgeSortPopupPreview() = PreviewFrame {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        FridgeSortDropdown(FridgeSortType.CATEGORY, onSelected = {}, initiallyExpanded = true)
    }
}

@Preview(name = "Fridge sort popup dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, showSystemUi = true)
@Composable
private fun FridgeSortPopupDarkPreview() = FridgeSortPopupPreview()

@Preview(name = "Recipe sort popup", showBackground = true, showSystemUi = true)
@Composable
private fun RecipeSortPopupPreview() = PreviewFrame {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        RecipeSortDropdown(DishSort.FEWEST_MISSING, onSelected = {}, initiallyExpanded = true)
    }
}

@Preview(name = "Recipe sort popup dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, showSystemUi = true)
@Composable
private fun RecipeSortPopupDarkPreview() = RecipeSortPopupPreview()

@Preview(name = "Profile · default", showBackground = true, showSystemUi = true)
@Composable
private fun ProfileScreenPreview() = MainTabPreview(BottomTab.PROFILE)

@Composable
private fun MainTabPreview(
    initialTab: BottomTab,
    fridgeEmpty: Boolean = false,
    recipeDishes: List<Dish>? = null
) = PreviewFrame {
    var selectedRoute by remember(initialTab) { mutableStateOf(initialTab.route) }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = { MainBottomNavigation(selectedRoute) { selectedRoute = it } }
    ) { contentPadding ->
        Box(Modifier.fillMaxSize().padding(contentPadding)) {
            when (selectedRoute) {
                Routes.FRIDGE -> PreviewFridgeContent(empty = fridgeEmpty)
                Routes.RECIPE -> RecipeContent(
                    dishes = remember { DishViewModel() },
                    onDishClick = {},
                    nickname = "요리",
                    previewDishes = recipeDishes
                )
                Routes.PROFILE -> PreviewProfileContent()
            }
        }
    }
}

@Composable
private fun PreviewFridgeContent(empty: Boolean = false) {
    val user = remember { UserViewModel(nickname = "요리") }
    val fridge = remember {
        FridgeViewModel().apply {
            if (!empty) addIngredients(
                listOf(
                    Ingredient("달걀"), Ingredient("양파"), Ingredient("두부"), Ingredient("감자"),
                    Ingredient("간장"), Ingredient("김치"), Ingredient("우유"), Ingredient("당근"),
                    Ingredient("대파"), Ingredient("버섯"), Ingredient("사과"), Ingredient("토마토")
                )
            )
        }
    }
    FridgeScreen(
        user = user,
        fridge = fridge,
        onAddIngredientClick = {},
        onManualAddClick = {}
    )
}

@Composable
private fun PreviewProfileContent() {
    val user = remember { UserViewModel(nickname = "요리") }
    val fridge = remember {
        FridgeViewModel().apply {
            addIngredients(listOf(Ingredient("간장"), Ingredient("소금"), Ingredient("식용유")))
        }
    }
    ProfileScreen(
        user = user,
        fridge = fridge,
        onEditNicknameClick = {},
        onEditUtensilClick = {},
        onEditAllergyClick = {},
        onEditPantryClick = {}
    )
}
