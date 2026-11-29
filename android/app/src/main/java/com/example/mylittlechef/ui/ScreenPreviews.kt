package com.example.mylittlechef.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.mylittlechef.model.Ingredient
import com.example.mylittlechef.ui.fridge.FridgeScreen
import com.example.mylittlechef.ui.onboarding.OnboardingDone
import com.example.mylittlechef.ui.onboarding.OnboardingNickname
import com.example.mylittlechef.ui.onboarding.OnboardingPantry
import com.example.mylittlechef.ui.profile.ProfileScreen
import com.example.mylittlechef.ui.recipe.RecipeContent
import com.example.mylittlechef.ui.theme.MyLittleChefTheme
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

@Preview(name = "Recipe · default", showBackground = true, showSystemUi = true)
@Composable
private fun RecipeScreenPreview() = MainTabPreview(BottomTab.RECIPE)

@Preview(name = "Profile · default", showBackground = true, showSystemUi = true)
@Composable
private fun ProfileScreenPreview() = MainTabPreview(BottomTab.PROFILE)

@Composable
private fun MainTabPreview(initialTab: BottomTab) = PreviewFrame {
    var selectedRoute by remember(initialTab) { mutableStateOf(initialTab.route) }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = { MainBottomNavigation(selectedRoute) { selectedRoute = it } }
    ) { contentPadding ->
        Box(Modifier.fillMaxSize().padding(contentPadding)) {
            when (selectedRoute) {
                Routes.FRIDGE -> PreviewFridgeContent()
                Routes.RECIPE -> RecipeContent(
                    dishes = remember { DishViewModel() },
                    onDishClick = {},
                    nickname = "요리"
                )
                Routes.PROFILE -> PreviewProfileContent()
            }
        }
    }
}

@Composable
private fun PreviewFridgeContent() {
    val user = remember { UserViewModel(nickname = "요리") }
    val fridge = remember {
        FridgeViewModel().apply {
            addIngredients(listOf(Ingredient("달걀"), Ingredient("양파"), Ingredient("두부")))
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
