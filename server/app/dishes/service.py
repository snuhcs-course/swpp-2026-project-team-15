# AI-generated with Claude Code (Sonnet 5.5), 2026-11-16; reviewed by Jaehyuk Choi.
"""Suggest, adapt and find videos for dishes the naive way: the model sees only the dish names and
the user's ingredients and answers with dishes plus what the user has and lacks. The service builds
the request (prompts.py), calls the model and has the answer checked (answers.py); it holds no
wording and no rules of its own. There is no rules fallback."""

from app.dishes.answers import (
    check_adapt,
    check_suggest,
    fewest_missing_first,
    search_url,
    strings,
)
from app.dishes.choices import ingredient_vocabulary, suggest_choices
from app.dishes.errors import MODEL_NOT_CONFIGURED, DishLLMError, VideoError
from app.dishes.prompts import adapt_request, suggest_request
from app.dishes.roles import Availability, ChatModel, DishCatalog, RecipeBook
from app.dishes.schemas import AdaptResponse, SuggestResponse, VideosResponse
from app.dishes.videos import VideoFinder
from app.dishes.youtube import thumbnail_url

NO_SUBSTITUTE = "냉장고 재료로는 마땅한 대체를 찾지 못했어요."


class DishService:
    def __init__(
        self,
        catalog: DishCatalog,
        llm: ChatModel | None = None,
        finder: VideoFinder | None = None,
        recipes: RecipeBook | None = None,
        *,
        assumed: frozenset[str] = frozenset(),
        names: Availability | None = None,
    ):
        self.catalog = catalog
        self.llm = llm
        self.finder = finder
        self.recipes = recipes
        self.assumed = assumed
        self.names = names  # who owns what: the same rule as the recipe view
        self._vocabulary = ingredient_vocabulary(catalog.all())

    def suggest(self, ingredients: list[str]) -> SuggestResponse:
        """Raises DishLLMError when the model is missing or fails."""
        if self.llm is None:
            raise DishLLMError(MODEL_NOT_CONFIGURED)
        names = [d.name for d in self.catalog.all()]
        choices = suggest_choices(ingredients, names, self._vocabulary, self.assumed, self.names)
        request = suggest_request(choices)
        data = self.llm.complete(
            request.system, request.user, request.name, request.schema, request.max_tokens
        )
        dishes = check_suggest(data, self.catalog, self.recipes, choices)
        if self.names is not None:
            owned = self.names.owned(ingredients)
            for dish in dishes:
                rows = self.recipes.ingredient_names(dish.id) if self.recipes is not None else None
                if rows is None:
                    entry = self.catalog.get(dish.id)
                    if entry is None:
                        continue
                    rows = [name for name in entry.key_ingredients if name not in entry.optional]
                dish.missing = [
                    row for row in rows if self.names.status(row, owned) == "unavailable"
                ]
        dishes = fewest_missing_first(dishes)
        dishes = [d.model_copy(update={"thumbnail_url": self._thumbnail(d.id)}) for d in dishes]
        return SuggestResponse(source="llm", dishes=dishes)

    def _thumbnail(self, dish_id: str) -> str | None:
        """No YouTube call: a removed video leaves a broken image, which the app replaces."""
        video_id = self.recipes.video_id(dish_id) if self.recipes is not None else None
        if video_id is None and self.finder is not None:
            video_id = self.finder.first_stored_id(dish_id)
        return thumbnail_url(video_id) if video_id else None

    def videos(self, dish_id: str) -> VideosResponse | None:
        """None when the dish is unknown. Raises VideoError when the lookup fails or is off."""
        dish = self.catalog.get(dish_id)
        if dish is None:
            return None
        if self.finder is None:
            raise VideoError(MODEL_NOT_CONFIGURED)
        videos, source = self.finder.lookup(dish_id, dish.name)
        return VideosResponse(
            dish_id=dish_id, videos=videos, search_url=search_url(dish.name), source=source
        )

    def adapt(
        self, dish_id: str, ingredients: list[str], missing: list[str]
    ) -> AdaptResponse | None:
        """None when the dish is unknown. Raises DishLLMError when the model call fails.

        The model names a substitute from the user's own ingredients (or none); the server only
        checks the JSON shape and that the substitute is one of those ingredients."""
        dish = self.catalog.get(dish_id)
        if dish is None:
            return None
        wanted = strings(missing)
        if not wanted:
            return AdaptResponse(
                dish_id=dish_id,
                substitutions=[],
                source="llm",
                note="부족한 재료가 없어요.",
            )
        if self.llm is None:
            raise DishLLMError(MODEL_NOT_CONFIGURED)
        owned = strings(ingredients)
        request = adapt_request(dish.name, wanted, owned)
        data = self.llm.complete(request.system, request.user, request.name, request.schema)
        subs = check_adapt(data, wanted, owned)
        return AdaptResponse(
            dish_id=dish_id,
            substitutions=subs,
            note="" if subs else NO_SUBSTITUTE,
            source="llm",
        )
