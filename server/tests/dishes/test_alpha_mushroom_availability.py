"""Compare the actual suggest, detail and revision routes with a scripted model answer."""

# Alpha feedback regression, assisted by Codex.
import pytest

from app.dishes.catalog import Catalog
from app.dishes.recipe_names import RecipeNames
from app.dishes.recipes import RecipeStore
from app.dishes.revision import Reviser
from app.dishes.schemas import SourceRecipe
from app.dishes.service import DishService
from tests.dishes.test_dishes import FakeLLM, client_for

DISH = "mushroom-fried-rice"


def mushroom_client(has_mushroom):
    names = RecipeNames.load()
    catalog = Catalog.load(names=names)
    source = SourceRecipe.model_validate(
        {
            "dish_id": DISH,
            "ingredients": [{"name": n} for n in ["밥", "대파", "버섯", "소금"]],
            "steps": [{"n": 1, "text": "버섯과 대파를 볶고 밥을 섞어요."}],
        }
    )
    recipes = RecipeStore({DISH: source})
    # Deliberately contradict the fridge in both directions.
    model = FakeLLM(
        {
            "dishes": [
                {
                    "name": "버섯볶음밥",
                    "have": ["밥"],
                    "missing": ["버섯"] if has_mushroom else [],
                }
            ]
        }
    )
    return client_for(
        DishService(catalog, model, recipes=recipes, assumed=catalog.staples, names=names),
        Reviser(catalog, names, model, recipes),
    ), model


@pytest.mark.parametrize("has_mushroom", [False, True])
def test_card_uses_same_fridge_and_source_recipe_as_detail(has_mushroom):
    fridge = ["밥", "대파"] + (["버섯"] if has_mushroom else [])
    client, model = mushroom_client(has_mushroom)
    request = {"dish_id": DISH, "ingredients": fridge}
    (card,) = (
        client.post("/dishes/suggest", json={"ingredients": fridge})
        .raise_for_status()
        .json()["dishes"]
    )
    detail = client.post("/dishes/recipe", json=request).raise_for_status().json()
    missing = [
        row["name"]
        for row, status in zip(detail["recipe"]["ingredients"], detail["availability"], strict=True)
        if status == "unavailable"
    ]
    assert card["id"] == detail["dish_id"] == DISH
    assert card["missing"] == missing == ([] if has_mushroom else ["버섯"])
    if not has_mushroom:
        result = client.post("/dishes/revise", json=request).raise_for_status().json()
        assert result["status"] == "refused"
        assert "버섯" in result["refusal_reason"]
        assert len(model.calls) == 1


def test_catalog_only_card_still_reports_missing_mushroom():
    names = RecipeNames.load()
    catalog = Catalog.load(names=names)
    model = FakeLLM({"dishes": [{"name": "버섯볶음밥", "have": ["밥"], "missing": []}]})
    service = DishService(catalog, model, names=names, assumed=catalog.staples)
    (card,) = service.suggest(["밥", "대파"]).dishes
    assert not card.has_recipe
    assert "버섯" in card.missing
