"""Alpha follow-ups for ingredient notes and explicitly omitted ingredients."""
# Codex-assisted regression tests.

from copy import deepcopy

import pytest

from app.dishes.catalog import Catalog
from app.dishes.recipe_names import RecipeNames
from app.dishes.recipes import RecipeStore
from app.dishes.revision import Reviser
from app.dishes.revision_check import Violation, check, identity_missing
from app.dishes.schemas import SourceRecipe
from tests.dishes.test_dishes import FakeLLM
from tests.dishes.test_revision import GOOD, RECIPE


@pytest.mark.parametrize("substitute", ["양파", "느타리버섯"])
def test_mushroom_dish_needs_a_mushroom_even_when_source_names_a_variety(substitute):
    names = RecipeNames.load()
    dish = "mushroom-fried-rice"
    recipe = SourceRecipe.model_validate(
        {
            "dish_id": dish,
            "ingredients": [{"name": "밥", "role": "main"}, {"name": "표고버섯", "role": "main"}],
            "steps": [{"n": 1, "text": "표고버섯과 밥을 볶아요."}],
        }
    )
    answer = {
        "can_revise": True,
        "ingredients": [{"name": "밥"}, {"name": substitute}],
        "steps": [f"{substitute}을 볶고 밥을 섞어요."],
        "changes": [
            {
                "kind": "substitution",
                "reason": f"표고버섯 대신 {substitute} 사용",
                "ingredient_refs": [2],
                "step_refs": [1],
            }
        ],
    }
    model = FakeLLM(answer)
    service = Reviser(Catalog.load(names=names), names, model, RecipeStore({dish: recipe}))
    result = service.revise(dish, ["밥", "대파", substitute])
    if substitute == "양파":
        assert result.status == "refused" and "버섯" in result.refusal_reason
        assert not model.calls
    else:
        assert result.status == "revised" and len(model.calls) == 1


def test_preparation_note_does_not_hide_namesake():
    recipe = SourceRecipe.model_validate(
        {**RECIPE, "ingredients": [{"name": "버섯 (손질한 것)", "role": "main"}]}
    )
    assert identity_missing("버섯볶음밥", recipe, ["unavailable"]) == ["버섯 (손질한 것)"]


@pytest.mark.parametrize("leak", [False, True])
def test_supplied_label_and_owned_but_omitted_egg(leak):
    names = RecipeNames.load()
    source = deepcopy(RECIPE)
    source["ingredients"][0]["name"] = "밥(식힌 것)"
    recipe = SourceRecipe.model_validate(source)
    inventory = ["밥", "김치", "계란"]
    owned = names.owned(inventory)
    status = [names.status(row.name, owned) for row in recipe.ingredients]
    raw = deepcopy(GOOD)
    raw["ingredients"][0]["name"] = "밥(식힌 것)"
    raw["changes"][1]["reason"] = "고명으로 쓰는 계란은 생략해요."
    if leak:
        raw["tips"] = ["마지막에 달걀을 풀어 넣으세요."]
        with pytest.raises(Violation) as error:
            check(raw, recipe, status, names, inventory)
        assert error.value.code == "mentions_unavailable"
    else:
        revised, _ = check(raw, recipe, status, names, inventory)
        assert revised.ingredients[0].name == "밥(식힌 것)"
