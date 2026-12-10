# AI-assisted with Codex (GPT-6.1 Sol), 2026-12-10; reviewed by Soohyun An
"""Mock-only contract checks for provider selection and optional Judge evidence."""

import json
from types import SimpleNamespace

import httpx
import pytest
from experiments.revision_evaluation import judge, judge_providers
from experiments.revision_evaluation.contract import fixture_root

OBSERVATION = fixture_root() / "observations" / "revised-after-reask-429__r01" / "attempt-001.json"


def valid_answer():
    """Return one binary schema-valid synthetic judgment for a revised result."""
    return {
        "method_choices": [],
        "required_adjustments": [],
        "criteria": {
            name: {
                "state": "not_applicable" if name in "BC" else "scored",
                "score": None if name in "BC" else 1,
                "reason": None,
                "evidence": None,
            }
            for name in "ABCDE"
        },
    }


@pytest.mark.parametrize(
    "provider,key,model",
    [
        ("gemini", "GEMINI_API_KEY", "gemini-test"),
        ("openai", "OPENAI_API_KEY", "gpt-test"),
    ],
)
def test_explicit_provider_uses_only_selected_model(
    provider, key, model, monkeypatch, tmp_path, capsys
):
    monkeypatch.setattr(judge, "SERVER_ENV_FILE", tmp_path / ".env")
    monkeypatch.setenv(key, "fake-key")
    called = []

    class Model:
        def complete(self, *args):
            called.append(("complete", args[0], args[3]))
            return valid_answer()

    def factory(selected, credential, selected_model, directory):
        called.append((selected, credential, selected_model, directory))
        return Model()

    monkeypatch.setattr(judge, "_provider_model", factory, raising=False)
    assert (
        judge.main(
            [str(OBSERVATION), "--allow-live-api", "--provider", provider, "--model", model],
            model_factory=lambda *_: pytest.fail("OpenRouter invoked"),
        )
        == 0
    )
    result = json.loads(capsys.readouterr().out)
    assert called[0] == (provider, "fake-key", model, None)
    assert len(called) == 2 and called[1][1] == judge.SYSTEM_PROMPT
    assert result["judge_model"] == model
    assert result["artifact_schema"] == judge.JUDGMENT_SCHEMA_ID


def test_provider_preview_and_blank_refusal_do_not_load_credentials(monkeypatch, tmp_path, capsys):
    def forbidden(*args, **kwargs):
        pytest.fail("preview/local refusal accessed credentials or provider")

    monkeypatch.setattr(judge, "load_dotenv", forbidden)
    monkeypatch.setattr(judge, "_provider_model", forbidden, raising=False)
    assert judge.main([str(OBSERVATION), "--provider", "openai"]) == 0
    assert json.loads(capsys.readouterr().out)["mode"] == "preview"

    raw = json.loads(
        (
            fixture_root() / "observations" / "refused-prescreen__r01" / "attempt-001.json"
        ).read_bytes()
    )
    raw["execution"]["final_service_response"]["refusal_reason"] = None
    path = tmp_path / "refused.json"
    path.write_text(json.dumps(raw), encoding="utf-8")
    assert judge.main([str(path), "--allow-live-api", "--provider", "openai"]) == 0
    result = json.loads(capsys.readouterr().out)
    assert result["judge_calls"] == 0 and result["judgment"]["criteria"]["A"]["score"] == 0


def test_output_dir_is_exclusive_and_rejection_never_publishes_judgment(
    monkeypatch, tmp_path, capsys
):
    monkeypatch.setattr(judge, "SERVER_ENV_FILE", tmp_path / ".env")
    monkeypatch.setenv("OPENAI_API_KEY", "fake-key")

    class BadModel:
        def complete(self, *args):
            return {"private": "not-a-judgment"}

    monkeypatch.setattr(judge, "_provider_model", lambda *_: BadModel(), raising=False)
    output = tmp_path / "new-evidence"
    args = [
        str(OBSERVATION),
        "--allow-live-api",
        "--provider",
        "openai",
        "--model",
        "gpt-test",
        "--output-dir",
        str(output),
    ]
    assert judge.main(args) == 2
    capsys.readouterr()
    assert json.loads((output / "status.json").read_bytes()) == {
        "status": "rejected",
        "failure_code": "output_rejected",
    }
    assert not (output / "judgment.json").exists()
    assert judge.main(args) == 2
    assert json.loads((output / "status.json").read_bytes())["failure_code"] == "output_rejected"


def test_openai_adapter_saves_raw_answer_before_judge_rejection(monkeypatch, tmp_path):
    """A schema-invalid answer remains available without becoming an accepted grade."""

    request_seen = []

    class Client:
        def __enter__(self):
            return self

        def __exit__(self, *args):
            return None

        responses = SimpleNamespace(
            create=lambda **request: (
                request_seen.append(request)
                or SimpleNamespace(
                    output_text='{"private":"answer"}',
                    status="completed",
                    incomplete_details=None,
                    usage=None,
                )
            )
        )

    monkeypatch.setattr("openai.OpenAI", lambda **kwargs: Client())
    model = judge_providers.OpenAIJudge("fake-key", "gpt-test", tmp_path)
    assert model.complete("system", "user", "result", {}, 1800) == {"private": "answer"}
    assert json.loads((tmp_path / "request.json").read_bytes())["store"] is False
    assert (tmp_path / "response.txt").read_text("utf-8") == '{"private":"answer"}'
    assert request_seen[0]["max_output_tokens"] == 4096


def test_gemini_adapter_saves_raw_answer_and_uses_one_attempt(monkeypatch, tmp_path):
    from google import genai

    seen = []

    class Client:
        def __enter__(self):
            return self

        def __exit__(self, *args):
            return None

        models = SimpleNamespace(
            generate_content=lambda **kwargs: (
                seen.append(kwargs)
                or SimpleNamespace(
                    text=json.dumps(valid_answer()),
                    candidates=[SimpleNamespace(finish_reason="STOP")],
                    usage_metadata=None,
                )
            )
        )

    monkeypatch.setattr(genai, "Client", lambda **kwargs: seen.append(kwargs) or Client())
    model = judge_providers.GeminiJudge("fake-key", "gemini-test", tmp_path)
    assert model.complete("system", "user", "result", {}, 1800) == valid_answer()
    assert seen[0]["http_options"].retry_options.attempts == 1
    assert seen[1]["model"] == "gemini-test"
    assert json.loads((tmp_path / "request.json").read_bytes())["provider"] == "gemini"
    assert (tmp_path / "response.txt").is_file()


def test_openrouter_evidence_never_saves_authorization(monkeypatch, tmp_path):
    answer = '{"message":"assistant"}'
    response = httpx.Response(
        200,
        json={
            "choices": [{"message": {"content": answer}, "finish_reason": "stop"}],
            "usage": None,
        },
    )
    transport = judge_providers.OpenRouterEvidenceTransport(tmp_path)
    monkeypatch.setattr(transport, "_inner", httpx.MockTransport(lambda request: response))
    request = httpx.Request(
        "POST",
        "https://openrouter.ai",
        headers={"Authorization": "Bearer secret"},
        json={"model": "test", "messages": []},
    )
    assert transport.handle_request(request) is response
    attempt = tmp_path / "attempt-001"
    assert json.loads((attempt / "request.json").read_bytes())["model"] == "test"
    assert (attempt / "response.txt").read_text("utf-8") == answer
    assert "secret" not in "".join(p.read_text("utf-8") for p in attempt.iterdir())
    transport.close()


def test_missing_selected_configuration_never_falls_back(monkeypatch, tmp_path, capsys):
    monkeypatch.setattr(judge, "SERVER_ENV_FILE", tmp_path / ".env")
    monkeypatch.setenv("OPENROUTER_API_KEY", "fallback-key")
    monkeypatch.setenv("OPENAI_API_KEY", "")
    monkeypatch.setenv("OPENAI_MODEL", "gpt-test")
    monkeypatch.setattr(judge, "_provider_model", lambda *_: pytest.fail("provider called"))
    assert judge.main([str(OBSERVATION), "--allow-live-api", "--provider", "openai"]) == 2
    captured = capsys.readouterr()
    assert not captured.out and captured.err == "revision Judge rejected the input\n"


@pytest.mark.parametrize("provider", ["openrouter", "gemini", "openai"])
def test_provider_failure_stops_and_preserves_existing_evidence(
    provider, monkeypatch, tmp_path, capsys
):
    from app.dishes.errors import DishLLMError

    monkeypatch.setattr(judge, "SERVER_ENV_FILE", tmp_path / ".env")
    monkeypatch.setenv(
        {
            "openrouter": "OPENROUTER_API_KEY",
            "gemini": "GEMINI_API_KEY",
            "openai": "OPENAI_API_KEY",
        }[provider],
        "fake-key",
    )

    class FailingModel:
        def complete(self, *args):
            raise DishLLMError("private provider message")

    monkeypatch.setattr(judge, "_provider_model", lambda *_: FailingModel())
    output = tmp_path / "new-evidence"
    assert (
        judge.main(
            [
                str(OBSERVATION),
                "--allow-live-api",
                "--provider",
                provider,
                "--model",
                "gpt-test",
                "--output-dir",
                str(output),
            ]
        )
        == 2
    )
    captured = capsys.readouterr()
    assert "private" not in captured.out + captured.err
    assert json.loads((output / "status.json").read_bytes()) == {
        "status": "error",
        "failure_code": "model_error",
    }
    assert (output / "source.json").is_file()
    assert not (output / "judgment.json").exists()


@pytest.mark.parametrize("provider", ["openrouter", "gemini", "openai"])
@pytest.mark.parametrize("missing", ["key", "model"])
def test_configuration_precedence_and_blanks(provider, missing, monkeypatch):
    key = {
        "openrouter": "OPENROUTER_API_KEY",
        "gemini": "GEMINI_API_KEY",
        "openai": "OPENAI_API_KEY",
    }[provider]
    monkeypatch.setenv(key, " " if missing == "key" else "fake-key")
    with pytest.raises(judge.JudgeInputError):
        judge._provider_configuration(provider, " " if missing == "model" else "test")
    monkeypatch.setenv(key, "fake-key")
    if provider != "openrouter":
        monkeypatch.setenv("GEMINI_MODEL" if provider == "gemini" else "OPENAI_MODEL", "env-model")
        assert judge._provider_configuration(provider, None) == ("fake-key", "env-model")
    assert judge._provider_configuration(provider, "explicit") == ("fake-key", "explicit")


@pytest.mark.parametrize("provider", ["gemini", "openai"])
@pytest.mark.parametrize("content", ["{broken", "[]", json.dumps(valid_answer())])
def test_sdk_output_and_client_closure(provider, content, monkeypatch, tmp_path):
    closed = []
    response = SimpleNamespace(
        output_text=content,
        text=content,
        status="completed",
        model="actual-model",
        model_version="actual-model",
        incomplete_details=None,
        usage=None,
        candidates=[SimpleNamespace(finish_reason="STOP")],
        usage_metadata=None,
    )

    class Client:
        def __enter__(self):
            return self

        def __exit__(self, *args):
            closed.append(True)

        responses = SimpleNamespace(create=lambda **kwargs: response)
        models = SimpleNamespace(generate_content=lambda **kwargs: response)

    monkeypatch.setattr(
        "openai.OpenAI" if provider == "openai" else "google.genai.Client",
        lambda **kwargs: Client(),
    )
    model = (judge_providers.OpenAIJudge if provider == "openai" else judge_providers.GeminiJudge)(
        "fake-key", "requested-model", tmp_path
    )
    if content == json.dumps(valid_answer()):
        assert model.complete("system", "user", "result", {}, 1800) == valid_answer()
    else:
        with pytest.raises(judge_providers.ProviderOutputError):
            model.complete("system", "user", "result", {}, 1800)
    assert closed == [True]
    assert (tmp_path / "response.txt").read_text("utf-8") == content
    metadata = json.loads((tmp_path / "response-metadata.json").read_bytes())
    assert metadata["response_model"] == "actual-model"


@pytest.mark.parametrize(
    "kind", ["incomplete", "context_length_exceeded", "max_output_tokens", "other"]
)
def test_openai_token_limit_status_is_bounded(kind, monkeypatch, tmp_path, capsys):
    from openai import BadRequestError

    monkeypatch.setattr(judge, "SERVER_ENV_FILE", tmp_path / ".env")
    monkeypatch.setenv("OPENAI_API_KEY", "secret-key")

    def create(**kwargs):
        if kind != "incomplete":
            raise BadRequestError(
                "private provider body secret-key",
                response=httpx.Response(400, request=httpx.Request("POST", "https://example.test")),
                body={"code": kind},
            )
        return SimpleNamespace(
            output_text="partial",
            status="incomplete",
            model="actual-model",
            incomplete_details=SimpleNamespace(
                reason="max_output_tokens",
                model_dump=lambda **kwargs: {"reason": "max_output_tokens"},
            ),
            usage=None,
        )

    class Client:
        def __enter__(self):
            return self

        def __exit__(self, *args):
            pass

        responses = SimpleNamespace(create=create)

    monkeypatch.setattr("openai.OpenAI", lambda **kwargs: Client())
    output = tmp_path / "evidence"
    assert (
        judge.main(
            [
                str(OBSERVATION),
                "--allow-live-api",
                "--provider",
                "openai",
                "--model",
                "gpt-test",
                "--output-dir",
                str(output),
            ]
        )
        == 2
    )
    assert json.loads((output / "status.json").read_bytes())["failure_code"] == (
        "model_error" if kind == "other" else "token_limit"
    )
    captured = capsys.readouterr()
    assert "secret-key" not in captured.out + captured.err
    assert "private provider" not in "".join(p.read_text("utf-8") for p in output.iterdir())


def test_storage_error_after_response_never_prints_success(monkeypatch, tmp_path, capsys):
    monkeypatch.setattr(judge, "SERVER_ENV_FILE", tmp_path / ".env")
    monkeypatch.setenv("OPENAI_API_KEY", "fake-key")
    monkeypatch.setattr(
        judge, "_provider_model", lambda *_: SimpleNamespace(complete=lambda *args: valid_answer())
    )
    original = judge.save_json

    def write(directory, name, value):
        if name == "judgment.json":
            raise OSError("secret storage detail")
        original(directory, name, value)

    monkeypatch.setattr(judge, "save_json", write)
    output = tmp_path / "evidence"
    assert (
        judge.main(
            [
                str(OBSERVATION),
                "--allow-live-api",
                "--provider",
                "openai",
                "--model",
                "test",
                "--output-dir",
                str(output),
            ]
        )
        == 2
    )
    captured = capsys.readouterr()
    assert not captured.out and "secret" not in captured.err
    assert json.loads((output / "status.json").read_bytes())["failure_code"] == "storage_error"
    assert (output / "source.json").is_file() and not (output / "judgment.json").exists()


def test_openrouter_encoding_error_is_not_swallowed(monkeypatch, tmp_path):
    response = httpx.Response(200, json={"choices": [{"message": {"content": "answer"}}]})
    transport = judge_providers.OpenRouterEvidenceTransport(tmp_path)
    transport._inner.close()
    monkeypatch.setattr(transport, "_inner", httpx.MockTransport(lambda request: response))

    def fail(*args):
        raise UnicodeError("private storage error")

    monkeypatch.setattr(judge_providers, "save_text", fail)
    with pytest.raises(OSError, match="could not encode Judge evidence"):
        transport.handle_request(
            httpx.Request("POST", "https://example.test", json={"model": "test"})
        )
    assert response.is_closed
    transport.close()
