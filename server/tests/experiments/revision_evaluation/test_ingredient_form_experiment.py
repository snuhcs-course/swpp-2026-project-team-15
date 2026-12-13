# AI-assisted with Codex, 2026-12-10; reviewed by Soohyun An
"""Focused offline checks for the isolated ingredient-form Pilot."""

import json
import shutil
import socket

import httpx
import pytest
from experiments.revision_evaluation import ingredient_form_experiment as experiment
from experiments.revision_evaluation import runner

from app.dishes import prompts
from tests.experiments.revision_evaluation.test_runner import answer, artifacts, setup


def test_candidate_is_one_anchored_replacement():
    baseline = prompts.REVISE_SYSTEM
    candidate = experiment.candidate_prompt(baseline)
    assert candidate.replace(experiment.REPLACEMENT, experiment.ANCHOR) == baseline
    with pytest.raises(ValueError):
        experiment.candidate_prompt(baseline.replace(experiment.ANCHOR, "changed"))


def test_prompt_scope_applies_to_recorded_initial_and_reask(tmp_path, monkeypatch):
    monkeypatch.setenv("OPENROUTER_API_KEY", "synthetic-key")
    monkeypatch.setattr(socket.socket, "connect", lambda *a: pytest.fail("network"))
    plan, metadata, kwargs = setup(repetitions=1)
    original = prompts.REVISE_SYSTEM
    candidate = experiment.candidate_prompt(original)
    sent = []

    def handle(request):
        sent.append(json.loads(request.content))
        return answer(
            {}
            if len(sent) == 1
            else {
                "can_revise": False,
                "refusal_reason": "synthetic refusal",
                "ingredients": [],
                "steps": [],
                "tips": [],
                "changes": [],
                "servings": 0,
            }
        )

    with experiment.prompt_scope(candidate):
        result = runner.run_new(
            plan,
            metadata,
            parent=tmp_path,
            transport_factory=lambda: httpx.MockTransport(handle),
            **kwargs,
        )
    assert prompts.REVISE_SYSTEM == original
    assert result.complete and len(sent) == 2
    assert all(x["messages"][0]["content"] == candidate for x in sent)
    _, _, observations = artifacts(tmp_path)
    assert all(c.request.system == candidate for c in observations[0].model_calls)
    review = tmp_path / "review"
    review.mkdir()
    for arm in ("baseline", "candidate"):
        shutil.copytree(tmp_path / "runner-test", review / "runs" / arm)
    value = plan.inputs["runner-case"].model_dump()
    experiment.write_review(
        review,
        {
            "selection": [{"case_id": "runner-case", "input": value, "reason": "synthetic"}],
            "staples": list(plan.effective_assumed_staples),
        },
    )
    text = (review / "human-review.md").read_text("utf-8")
    assert "| Baseline | | | | | | | |" in text
    assert "| Candidate | | | | | | | |" in text


def test_prompt_scope_restores_after_error():
    original = prompts.REVISE_SYSTEM
    with pytest.raises(RuntimeError), experiment.prompt_scope("synthetic"):
        raise RuntimeError("synthetic")
    assert prompts.REVISE_SYSTEM == original


def test_pair_never_starts_second_arm_after_error(tmp_path):
    seen = []

    def run(arm, directory):
        seen.append(arm)
        raise ValueError("synthetic operational failure")

    with pytest.raises(ValueError):
        experiment.run_pair(tmp_path, run=run)
    assert seen == ["baseline"]
    with pytest.raises(FileExistsError):
        experiment.run_pair(tmp_path, run=run)


def test_pair_uses_distinct_outputs_and_stops_on_failed_receipt(tmp_path):
    seen = []

    def run(arm, directory):
        seen.append((arm, directory))
        return {"complete": False}

    assert experiment.run_pair(tmp_path, run=run) == [{"complete": False}]
    assert seen == [("baseline", tmp_path / "runs" / "baseline")]


@pytest.fixture
def frozen(tmp_path, monkeypatch):
    """Small disposable source/config receipts, never historical experiment writes."""
    monkeypatch.setattr(experiment, "frozen_plan", lambda config: None)
    source = tmp_path / "source.json"
    experiment.save(source, {"case_id": "synthetic", "input": {}})
    systems = {
        "baseline": prompts.REVISE_SYSTEM,
        "candidate": experiment.candidate_prompt(prompts.REVISE_SYSTEM),
    }
    config = {
        "selection": [
            {
                "human_id": id,
                "case_id": "synthetic",
                "source": str(source),
                "source_sha256": experiment.digest(source),
                "input": {},
            }
            for id in experiment.SELECTED
        ],
        "model": experiment.MODEL,
        "temperature": 0,
        "max_tokens": 4096,
        "http_cap_per_arm": 36,
        "prompts": systems,
        "prompt_sha256": {
            k: experiment.hashlib.sha256(v.encode()).hexdigest() for k, v in systems.items()
        },
        "file_sha256": {},
    }
    experiment.save(tmp_path / "experiment.json", config)
    return tmp_path, source


def test_preview_never_reads_credentials_or_calls_network(frozen, monkeypatch, capsys):
    import dotenv

    root, _ = frozen
    monkeypatch.setattr(dotenv, "load_dotenv", lambda *a, **kw: pytest.fail("credentials"))
    monkeypatch.setattr(socket.socket, "connect", lambda *a: pytest.fail("network"))
    assert experiment.main(["--root", str(root)]) == 0
    result = json.loads(capsys.readouterr().out)
    assert result["selected"] == 6 and result["http_cap_total"] == 72
    assert not (root / "started.json").exists()


def test_source_drift_blocks_before_live_arm(frozen):
    root, source = frozen
    source.write_bytes(source.read_bytes() + b" ")
    with pytest.raises(ValueError, match="source changed"):
        experiment.verify(root)
    assert not (root / "started.json").exists()


def test_pair_has_two_fresh_arms_and_no_implicit_rerun(tmp_path):
    seen = []

    def run(arm, directory):
        seen.append(directory)
        return {"arm": arm, "complete": True, "http_attempts": 36}

    results = experiment.run_pair(tmp_path, run=run)
    assert len(results) == 2 and len(set(seen)) == 2
    assert sum(x["http_attempts"] for x in results) == 72
    with pytest.raises(FileExistsError):
        experiment.run_pair(tmp_path, run=run)


def test_arm_freezes_effective_prompt_and_delegates_fixed_budget(frozen, monkeypatch):
    from types import SimpleNamespace

    import dotenv
    from experiments.revision_evaluation import cli

    root, _ = frozen
    config = experiment.verify(root)
    config["code_identity"] = {"synthetic": True}
    config["manifest_path"] = str(root / "synthetic-manifest.json")
    config["recipes_path"] = str(root / "synthetic-recipes.json")
    monkeypatch.setattr(experiment, "verify", lambda root: config)
    monkeypatch.setattr(
        experiment,
        "capture_code_identity",
        lambda: SimpleNamespace(model_dump=lambda: config["code_identity"]),
    )
    monkeypatch.setattr(dotenv, "load_dotenv", lambda *a, **kw: None)
    original = prompts.REVISE_SYSTEM

    def run(args):
        assert args[args.index("--max-http-attempts") + 1] == "36"
        assert args[args.index("--model") + 1] == experiment.MODEL
        assert prompts.REVISE_SYSTEM == config["prompts"]["candidate"]
        receipt = experiment.read(root / "candidate-receipt.json")
        assert receipt["effective_system_sha256"] == config["prompt_sha256"]["candidate"]
        assert receipt["experiment_sha256"] == experiment.digest(root / "experiment.json")
        return 0

    monkeypatch.setattr(cli, "main", run)
    monkeypatch.setattr(experiment, "inspect_arm", lambda *a: {"complete": True})
    assert experiment.execute_arm(root, "candidate") == {"complete": True}
    assert prompts.REVISE_SYSTEM == original
