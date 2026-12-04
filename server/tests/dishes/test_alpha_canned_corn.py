"""Alpha regression for canned corn in recipe and revision ingredient checks."""

from itertools import product

from app.dishes.recipe_names import RecipeNames


def test_canned_corn_spellings_are_interchangeable():
    names = RecipeNames.load()
    canned = ("캔 옥수수", "통조림 옥수수", "옥수수통조림", "옥수수 캔")
    for fridge, row in product(canned, repeat=2):
        assert names.status(row, names.owned([fridge])) == "owned"
    assert names.status("옥수수", names.owned(["통조림 옥수수"])) == "owned"
    for other in ("생옥수수", "옥수수", "옥수수전분", "참치통조림"):
        assert names.status("캔 옥수수", names.owned([other])) == "unavailable"
