"""Replay the alpha inventory failures through the team's runner with local HTTP responses."""
# Codex-assisted alpha regression. No external model, keys, or production data required.

import json
from copy import deepcopy

import httpx
from experiments.revision_evaluation.live import LiveSettings
from experiments.revision_evaluation.planning import build_plan, load_manifest
from experiments.revision_evaluation.provenance import prepare_metadata
from experiments.revision_evaluation.runner import run_new
from experiments.revision_evaluation.staples import StaplesSnapshot

from app.dishes.recipes import RecipeStore


def test_alpha_revision_quality(tmp_path, monkeypatch):
    fridge = ["밥", "대파"]
    rice = "garlic-fried-rice"
    mushroom = "mushroom-fried-rice"
    recipes = {}
    for dish, extra in [(mushroom, "버섯"), (rice, "캔 옥수수")]:
        aromatic = "대파" if dish == mushroom else "다진마늘"
        recipes[dish] = {
            "dish_id": dish,
            "servings": 1,
            "ingredients": [
                {"name": "밥", "role": "main"},
                {"name": aromatic},
                {"name": extra},
                {"name": "식용유"},
            ],
            "steps": [{"n": 1, "text": f"식용유에 {aromatic}, {extra}를 볶고 밥을 섞어요."}],
        }
    recipes_file = tmp_path / "recipes.json"
    recipes_file.write_text(json.dumps({"schema": 1, "recipes": recipes}), encoding="utf-8")
    clean = {
        "can_revise": True,
        "servings": 1,
        "ingredients": [{"name": n} for n in ["밥", "다진마늘", "식용유"]],
        "steps": ["식용유에 다진마늘을 볶고 밥을 넣어 섞어요."],
        "tips": [],
        "changes": [
            {
                "kind": "omission",
                "reason": "캔 옥수수가 없어 빼요.",
                "ingredient_refs": [3],
                "step_refs": [1],
            }
        ],
    }
    unowned = deepcopy(clean)
    unowned["ingredients"].append({"name": "통조림 옥수수"})
    leaked = {**clean, "steps": ["다진마늘과 통조림 옥수수를 식용유에 볶고 밥을 섞어요."]}
    note = deepcopy(clean)
    note["ingredients"].append({"name": "식용유(통조림 옥수수 포함)"})
    cases = [
        ("missing-mushroom", mushroom, [], "refused", None),
        ("unowned-row", rice, [unowned, unowned], "check_failed", "unavailable_ingredient"),
        ("dropped-in-step", rice, [leaked, leaked], "check_failed", "mentions_unavailable"),
        ("unowned-in-note", rice, [note, note], "check_failed", "unavailable_ingredient"),
        ("clean-omission", rice, [clean], "revised", None),
        ("corrected-on-retry", rice, [leaked, clean], "revised", None),
    ]
    manifest = tmp_path / "manifest.json"
    manifest.write_text(
        json.dumps(
            {
                "schema": 1,
                "cases": [
                    {"id": key, "dish_id": dish, "ingredients": fridge} for key, dish, *_ in cases
                ],
            }
        ),
        encoding="utf-8",
    )
    snapshot = StaplesSnapshot()
    catalog, store = snapshot.catalog(), RecipeStore.load(recipes_file)
    plan = build_plan(
        load_manifest(manifest),
        [case[0] for case in cases],
        1,
        recipes=store,
        catalog=catalog,
        snapshot=snapshot,
    )
    settings = LiveSettings("offline/alpha-scripted", 10)
    metadata = prepare_metadata(
        "alpha-quality", plan, settings, manifest_path=manifest, recipes_path=recipes_file
    )
    scripts = iter(case[2] for case in cases)

    def transport():
        replies = iter(next(scripts))

        def reply(request):
            return httpx.Response(
                200,
                json={
                    "choices": [
                        {"finish_reason": "stop", "message": {"content": json.dumps(next(replies))}}
                    ]
                },
            )

        return httpx.MockTransport(reply)

    # The runner requires an opt-in and a placeholder even with an in-process HTTP transport.
    monkeypatch.setenv("OPENROUTER_API_KEY", "offline-test-placeholder")
    run_new(
        plan,
        metadata,
        parent=tmp_path,
        snapshot=snapshot,
        catalog=catalog,
        recipes=store,
        settings=settings,
        allow_live_api=True,
        transport_factory=transport,
    )
    for key, dish, replies, outcome, code in cases:
        path = tmp_path / "alpha-quality" / "observations" / f"{key}__r01" / "attempt-001.json"
        record = json.loads(path.read_text(encoding="utf-8"))
        execution = record["execution"]
        result = execution["final_service_response"]
        assert execution["terminal_outcome"] == outcome, key
        assert len(record["model_calls"]) == len(replies), key
        assert result["original"]["dish_id"] == dish
        if outcome == "refused":
            assert execution["outcome_source"] == "prescreen" and "버섯" in result["refusal_reason"]
        if outcome != "revised":
            assert result["revised"] is None
        if code:
            assert result["error"]["code"] == code
        if outcome == "revised":
            assert result["revised"]["steps"][0]["text"] == clean["steps"][0]
            assert [row["name"] for row in result["revised"]["ingredients"]] == [
                "밥",
                "다진마늘",
                "식용유",
            ]
