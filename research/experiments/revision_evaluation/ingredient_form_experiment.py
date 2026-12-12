# AI-assisted with Codex, 2026-12-10; reviewed by Soohyun An
"""Research-only paired ingredient-form Pilot; never changes production files.

Bash, from the repository root (activate the server environment first)::

    export PYTHONPATH=server:research
    pilot() { python -m experiments.revision_evaluation.ingredient_form_experiment "$@"; }
    pilot_root=data/dish-revision-evaluation/ingredient-form-pilot-v1
    pilot --root "$pilot_root" --prepare
    pilot --root "$pilot_root"
    pilot --root "$pilot_root" --allow-live-api

Preparation freezes existing inputs without loading credentials. Default mode is preview.
Live mode runs two fresh child processes, never resumes, and retains partial evidence.
"""

import argparse
import hashlib
import json
import subprocess
import sys
from contextlib import contextmanager
from pathlib import Path

from app.dishes import prompts
from app.dishes.recipes import RecipeStore

from .compatibility import REPO_ROOT, capture_code_identity
from .contract import Observation, RunMetadata, RunSummary
from .planning import ManifestCase, build_plan
from .staples import StaplesSnapshot

ANCHOR = "The ingredient list and the steps must agree."
REPLACEMENT = (
    "The ingredient list and steps must agree with each other and the available ingredient "
    "forms; when a supplied form differs from the source, use that supplied name and adapt "
    "preparation and cooking actions to it."
)
MODEL = "google/gemini-2.5-flash-lite"
CAP = 36
SELECTED = {
    "H037": "conflict: whole/sliced garlic demanded although only minced garlic is available",
    "H052": "conflict: whole garlic demanded although only minced garlic is available",
    "H098": "conflict: whole-garlic slicing remains; identity/sauce defects are confounders",
    "H002": "control: previously Human A-E Pass; model-invoking revised response",
    "H006": "control: previously Human A-E Pass; model-invoking revised response",
    "H077": "control: previously Human A-E Pass; model-invoking revised response",
}


def read(path):
    """Read a local JSON artifact without attempting repairs."""
    return json.loads(Path(path).read_bytes())


def digest(path):
    """Hash exact bytes, not a reserialization."""
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def save(path, value):
    """Exclusively publish new experiment data; existing outputs are never replaced."""
    with Path(path).open("x", encoding="utf-8", newline="\n") as stream:
        json.dump(value, stream, ensure_ascii=True, indent=2)
        stream.write("\n")


def candidate_prompt(baseline):
    """Replace only the reviewed sentence, failing closed on Baseline drift."""
    if baseline.count(ANCHOR) != 1:
        raise ValueError("Baseline prompt anchor changed")
    return baseline.replace(ANCHOR, REPLACEMENT)


@contextmanager
def prompt_scope(system):
    """Override the experiment process only, before request construction and tracing."""
    original = prompts.REVISE_SYSTEM
    try:
        prompts.REVISE_SYSTEM = system
        yield
    finally:
        prompts.REVISE_SYSTEM = original


def frozen_plan(config):
    """Rebuild the existing Runner plan and require exact saved inputs/availability."""
    rows = config["selection"]
    snapshot = StaplesSnapshot(config["staples"])
    recipes = RecipeStore.load(config["recipes_path"])
    catalog = snapshot.catalog()
    cases = [ManifestCase.model_validate(x) for x in read(config["manifest_path"])["cases"]]
    plan = build_plan(
        cases,
        [x["case_id"] for x in rows],
        1,
        recipes=recipes,
        catalog=catalog,
        snapshot=snapshot,
    )
    if any(plan.inputs[x["case_id"]].model_dump() != x["input"] for x in rows):
        raise ValueError("current input policy differs from frozen observations")
    return plan, snapshot, catalog, recipes


def prepare(root):
    """Freeze six reviewed service cases and both arms before any paid request."""
    root = root.resolve()
    if root.exists():
        raise FileExistsError("experiment destination exists")
    index = REPO_ROOT / "data/dish-revision-evaluation/service-revision-human-100-v1/selection.json"
    by_id = {x["human_id"]: x for x in read(index)["samples"]}
    selected, recipes, staples = [], {}, None
    for human_id, reason in SELECTED.items():
        row = by_id[human_id]
        source = REPO_ROOT / row["observation"]
        if digest(source) != row["source_sha256"]:
            raise ValueError("historical source changed")
        obs = Observation.model_validate(read(source))
        if obs.execution.terminal_outcome != "revised" or not obs.model_calls:
            raise ValueError("selected case is not a model-invoking revision")
        value = obs.input.model_dump()
        if staples is not None and staples != value["effective_assumed_staples"]:
            raise ValueError("different staples across selected cases")
        staples = value["effective_assumed_staples"]
        recipes[value["dish_id"]] = value["original_recipe"]
        selected.append(
            {
                "human_id": human_id,
                "case_id": obs.case_id,
                "source": str(source),
                "source_sha256": digest(source),
                "reason": reason,
                "input": value,
            }
        )
    if len({x["case_id"] for x in selected}) != 6 or len(recipes) != 6:
        raise ValueError("Pilot requires six distinct cases and recipes")
    baseline = prompts.REVISE_SYSTEM
    systems = {"baseline": baseline, "candidate": candidate_prompt(baseline)}
    code = capture_code_identity().model_dump()
    root.mkdir(parents=True, exist_ok=False)
    manifest_path, recipes_path = root / "manifest.json", root / "recipes.json"
    save(
        manifest_path,
        {
            "schema": 1,
            "cases": [
                {
                    "id": x["case_id"],
                    "dish_id": x["input"]["dish_id"],
                    "ingredients": x["input"]["supplied_ingredients"],
                }
                for x in selected
            ],
        },
    )
    save(recipes_path, {"schema": 1, "recipes": recipes})
    config = {
        "selection": selected,
        "staples": staples,
        "prompts": systems,
        "code_identity": code,
        "prompt_sha256": {k: hashlib.sha256(v.encode()).hexdigest() for k, v in systems.items()},
        "manifest_path": str(manifest_path),
        "recipes_path": str(recipes_path),
        "model": MODEL,
        "temperature": 0,
        "max_tokens": 4096,
        "http_cap_per_arm": CAP,
        "file_sha256": {
            str(p): digest(p)
            for p in [
                manifest_path,
                recipes_path,
                Path(__file__),
                Path(prompts.__file__),
            ]
        },
    }
    frozen_plan(config)
    save(root / "experiment.json", config)
    return config


def verify(root):
    """Reject changed sources, settings, prompt strings or experiment files offline."""
    config = read(root / "experiment.json")
    if [x["human_id"] for x in config["selection"]] != list(SELECTED):
        raise ValueError("authorized selection changed")
    if (
        config["model"],
        config["temperature"],
        config["max_tokens"],
        config["http_cap_per_arm"],
    ) != (MODEL, 0, 4096, CAP):
        raise ValueError("experiment settings changed")
    if config["prompts"] != {
        "baseline": prompts.REVISE_SYSTEM,
        "candidate": candidate_prompt(prompts.REVISE_SYSTEM),
    }:
        raise ValueError("effective prompt changed")
    if any(digest(p) != sha for p, sha in config["file_sha256"].items()):
        raise ValueError("experiment file changed")
    for row in config["selection"]:
        source = read(row["source"])
        if (
            digest(row["source"]) != row["source_sha256"]
            or source["input"] != row["input"]
            or source["case_id"] != row["case_id"]
        ):
            raise ValueError("source changed")
    if config["prompt_sha256"] != {
        k: hashlib.sha256(v.encode()).hexdigest() for k, v in config["prompts"].items()
    }:
        raise ValueError("effective prompt digest mismatch")
    frozen_plan(config)
    return config


def inspect_arm(directory, config, arm):
    """Validate contract artifacts and exact prompts without assigning quality scores."""
    summary = RunSummary.model_validate(read(directory / "summary.json"))
    metadata = RunMetadata.model_validate(read(directory / "metadata.json"))
    if metadata.http_attempt_budget.maximum != CAP or summary.totals.http_attempts > CAP:
        raise ValueError("HTTP budget mismatch")
    observations = [
        Observation.model_validate(read(directory / ref)) for ref in summary.observation_refs
    ]
    expected = {x["case_id"]: x["input"] for x in config["selection"]}
    for obs in observations:
        if obs.input.model_dump() != expected[obs.case_id]:
            raise ValueError("recorded input mismatch")
        if any(call.request.system != config["prompts"][arm] for call in obs.model_calls):
            raise ValueError("recorded effective prompt mismatch")
    errors = sum(getattr(summary.outcomes, k) for k in ("api_error", "response_error"))
    return {
        "arm": arm,
        "complete": summary.complete and not errors,
        "runner_complete": summary.complete,
        "outcomes": summary.outcomes.model_dump(),
        "http_attempts": summary.totals.http_attempts,
    }


def execute_arm(root, arm):
    """Child-process entry: preserve Runner policy and publish the effective prompt receipt."""
    from dotenv import load_dotenv

    from . import cli

    config = verify(root)
    if capture_code_identity().model_dump() != config["code_identity"]:
        raise ValueError("code provenance changed")
    receipt = root / f"{arm}-receipt.json"
    save(
        receipt,
        {
            "arm": arm,
            "experiment_sha256": digest(root / "experiment.json"),
            "effective_system": config["prompts"][arm],
            "effective_system_sha256": config["prompt_sha256"][arm],
            "code_identity": config["code_identity"],
            "model": MODEL,
            "max_tokens": 4096,
            "http_cap": CAP,
            "runner_prompt_identity": "production module bytes, not effective string",
        },
    )
    load_dotenv(REPO_ROOT / "server/.env", override=False)
    with prompt_scope(config["prompts"][arm]):
        code = cli.main(
            [
                "--manifest",
                config["manifest_path"],
                "--recipes",
                config["recipes_path"],
                "--model",
                MODEL,
                "--repetitions",
                "1",
                "--max-http-attempts",
                str(CAP),
                "--run-id",
                arm,
                "--output-parent",
                str(root / "runs"),
                "--allow-live-api",
            ]
        )
    if code:
        raise ValueError("Runner stopped; preserve outputs without restarting")
    return inspect_arm(root / "runs" / arm, config, arm)


def run_pair(root, *, run):
    """Start each arm at most once, retaining the first failure without later billing."""
    save(root / "started.json", {"arms": ["baseline", "candidate"], "total_http_cap": 72})
    results = []
    for arm in ("baseline", "candidate"):
        result = run(arm, root / "runs" / arm)
        results.append(result)
        if not result["complete"]:
            break
    save(root / "execution.json", results)
    return results


def write_review(root, config):
    """Render original and both outputs together, leaving every Human decision blank."""

    def cell(value):
        return str(value).replace("|", "\\|").replace("\n", "<br>")

    def ingredients(value):
        return "; ".join(f"{x['name']} ({x.get('amount') or '미기재'})" for x in value)

    arms = {}
    lines = [
        "# Ingredient-form Pilot: Human review",
        "",
        "주 지표: 보유 형태 불일치 해소 여부와 B. C는 선택한 변경의 후속 조정, A/D/E는 회귀 확인.",
        "문제 3건·대조 3건, 각 1회인 탐색 실험이다. 이전 Human labels는 변경하지 않는다.",
        "크림파스타에는 정체성·소스 결함도 섞여 있다. "
        "거절로 문제가 사라져도 수정 품질 개선으로 단정하지 않는다.",
        "정상 종료와 Human Pass는 다르며, 빈칸은 사람이 직접 입력한다.",
        "",
        "| Arm | Outcomes | Model requests | HTTP attempts | Re-asks | Revision seconds | "
        "Input/output known tokens |",
        "| --- | --- | ---: | ---: | ---: | ---: | --- |",
    ]
    for arm in ("baseline", "candidate"):
        directory = root / "runs" / arm
        summary = RunSummary.model_validate(read(directory / "summary.json"))
        arms[arm] = {
            x.case_id: x
            for x in [
                Observation.model_validate(read(directory / ref))
                for ref in summary.observation_refs
            ]
        }
        t = summary.totals
        lines.append(
            f"| {arm} | {cell(summary.outcomes.model_dump())} | {t.logical_calls} | "
            f"{t.http_attempts} | {t.reasks} | {t.revision_s.value} | "
            f"{cell(t.tokens.model_dump())} |"
        )
    for row in config["selection"]:
        original = row["input"]["original_recipe"]
        outputs = {}
        lines.extend(
            [
                "",
                f"## {row['case_id']} · {row['input']['dish_name']}",
                "",
                f"선정: {row['reason']}",
                "",
                "보유: " + cell(", ".join(row["input"]["supplied_ingredients"])),
                "",
                "기본 양념·물: " + cell(", ".join(config["staples"])),
                "",
            ]
        )
        for arm, by_case in arms.items():
            obs = by_case.get(row["case_id"])
            response = obs.execution.final_service_response if obs else None
            outputs[arm] = (response.get("revised") or {}) if response else {}
            refusal_reason = response.get("refusal_reason") if response else None
            lines.extend(
                [
                    (
                        f"{arm}: {obs.execution.terminal_outcome if obs else 'missing'}; "
                        f"거절 사유: {cell(refusal_reason) if refusal_reason else '—'}"
                    ),
                    "",
                ]
            )
        lines.extend(
            [
                "| 항목/단계 위치 | 원본 | Baseline | Candidate |",
                "| --- | --- | --- | --- |",
            ]
        )
        values = [original, outputs["baseline"], outputs["candidate"]]
        lines.append(
            "| 재료 | "
            + " | ".join(cell(ingredients(x.get("ingredients", []))) or "—" for x in values)
            + " |"
        )
        for index in range(max(len(x.get("steps", [])) for x in values)):
            cells = [
                cell(x["steps"][index]["text"]) if index < len(x.get("steps", [])) else "—"
                for x in values
            ]
            lines.append(f"| 위치 {index + 1} | " + " | ".join(cells) + " |")
        lines.append(
            "| tips | "
            + " | ".join(cell("; ".join(x.get("tips", []))) or "—" for x in values)
            + " |"
        )
        for arm, by_case in arms.items():
            obs = by_case.get(row["case_id"])
            response = obs.execution.final_service_response if obs else None
            changes = response.get("changes", []) if response else []
            lines.extend(
                [
                    "",
                    f"{arm} changes: " + cell(json.dumps(changes, ensure_ascii=False)),
                    "",
                ]
            )
        lines.extend(
            [
                "| Arm | 형태 불일치 해소 여부 | A | B | C | D | E | Notes |",
                "| --- | --- | --- | --- | --- | --- | --- | --- |",
                "| Baseline | | | | | | | |",
                "| Candidate | | | | | | | |",
            ]
        )
    with (root / "human-review.md").open("x", encoding="utf-8", newline="\n") as stream:
        stream.write("\n".join(lines) + "\n")


def main(argv=None):
    """Prepare/preview offline; live opt-in is separate and has no resume path."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, required=True)
    parser.add_argument("--prepare", action="store_true")
    parser.add_argument("--allow-live-api", action="store_true")
    parser.add_argument("--arm", choices=("baseline", "candidate"), help=argparse.SUPPRESS)
    args = parser.parse_args(argv)
    root = args.root.resolve()
    if args.prepare:
        if args.allow_live_api or args.arm:
            parser.error("preparation must be offline")
        config = prepare(root)
    else:
        config = verify(root)
    if not args.allow_live_api:
        print(
            json.dumps(
                {
                    "mode": "preview",
                    "selected": len(config["selection"]),
                    "arms": 2,
                    "http_cap_total": 72,
                    "prompt_sha256": config["prompt_sha256"],
                }
            )
        )
        return 0
    if args.arm:
        result = execute_arm(root, args.arm)
        return 0 if result["complete"] else 2

    def run(arm, directory):
        if directory.exists():
            raise FileExistsError("Runner destination exists")
        with (
            (root / f"{arm}-stdout.log").open("xb") as out,
            (root / f"{arm}-stderr.log").open("xb") as err,
        ):
            completed = subprocess.run(
                [
                    sys.executable,
                    "-m",
                    __spec__.name,
                    "--root",
                    str(root),
                    "--arm",
                    arm,
                    "--allow-live-api",
                ],
                cwd=REPO_ROOT,
                stdout=out,
                stderr=err,
                timeout=1200,
                check=False,
            )
        if completed.returncode:
            raise ValueError("arm stopped; retain evidence and do not restart")
        return inspect_arm(directory, config, arm)

    results = run_pair(root, run=run)
    if len(results) == 2 and all(x["complete"] for x in results):
        write_review(root, config)
    print(json.dumps(results))
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception:  # noqa: BLE001 - do not expose credentials through unexpected errors
        print(
            "ingredient-form experiment stopped; inspect preserved local artifacts",
            file=sys.stderr,
        )
        raise SystemExit(2) from None
