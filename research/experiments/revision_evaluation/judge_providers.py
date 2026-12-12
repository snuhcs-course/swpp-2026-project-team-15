# AI-assisted with Codex (GPT-6.1 Sol), 2026-12-10; reviewed by Soohyun An
"""Provider adapters and key-free evidence for the research-only Revision Judge."""

from __future__ import annotations

import json
from pathlib import Path
from typing import Any

import httpx

from app.dishes.errors import DishLLMError


class ProviderOutputError(ValueError):
    """A provider returned content that cannot satisfy the structured contract."""


class ProviderTokenLimitError(DishLLMError):
    """An allowlisted OpenAI token limit requires the caller to stop its batch."""


def save_json(directory: Path, name: str, value: object) -> None:
    """Write one UTF-8 evidence file exclusively, without repairing prior files."""
    with (directory / name).open("x", encoding="utf-8", newline="\n") as stream:
        json.dump(value, stream, ensure_ascii=True, indent=2)
        stream.write("\n")


def save_text(directory: Path, value: str) -> None:
    """Preserve available assistant text before parsing or judgment validation."""
    with (directory / "response.txt").open("xb") as stream:
        stream.write(value.encode("utf-8"))


class OpenRouterEvidenceTransport(httpx.BaseTransport):
    """Observe owned HTTP attempts without altering the shared client's retry policy."""

    def __init__(self, directory: Path):
        self._inner = httpx.HTTPTransport()
        self._directory = directory
        self._count = 0

    def handle_request(self, request: httpx.Request) -> httpx.Response:
        self._count += 1
        attempt = self._directory / f"attempt-{self._count:03d}"
        attempt.mkdir()
        # HTTP authorization headers are never persisted.
        save_json(attempt, "request.json", json.loads(request.content))
        response = self._inner.handle_request(request)
        try:
            response.read()
            save_json(attempt, "http-status.json", {"status_code": response.status_code})
            if response.status_code == 200:
                try:
                    envelope = response.json()
                    choice = envelope["choices"][0]
                    answer = choice["message"]["content"]
                except (ValueError, KeyError, IndexError, TypeError):
                    # The shared client remains responsible for malformed HTTP bodies.
                    return response
                # Storage errors must propagate, including UnicodeError (a ValueError).
                if isinstance(answer, str):
                    save_text(attempt, answer)
                save_json(
                    attempt,
                    "response-metadata.json",
                    {
                        "provider": "openrouter",
                        "model": json.loads(request.content).get("model"),
                        "response_model": envelope.get("model"),
                        "finish_reason": choice.get("finish_reason"),
                        "usage": envelope.get("usage"),
                    },
                )
            return response
        except UnicodeError:
            # DishLLM treats ValueError as model rejection; encoding failures are storage.
            response.close()
            raise OSError("could not encode Judge evidence") from None
        except BaseException:
            response.close()
            raise

    def close(self) -> None:
        self._inner.close()


class GeminiJudge:
    """Adapt one non-retried Gemini structured call to Judge.complete()."""

    def __init__(self, api_key: str, model: str, directory: Path | None):
        self._api_key, self._model, self._directory = api_key, model, directory

    def complete(self, system: str, user: str, name: str, schema: dict, max_tokens: int) -> dict:
        from google import genai
        from google.genai import types

        request = {
            "provider": "gemini",
            "model": self._model,
            "system_instruction": system,
            "contents": user,
            "response_mime_type": "application/json",
            "response_json_schema": schema,
            "temperature": 0,
            "max_output_tokens": max_tokens,
        }
        if self._directory is not None:
            save_json(self._directory, "request.json", request)
        try:
            with genai.Client(
                api_key=self._api_key,
                vertexai=False,
                http_options=types.HttpOptions(
                    timeout=30_000, retry_options=types.HttpRetryOptions(attempts=1)
                ),
            ) as client:
                response = client.models.generate_content(
                    model=self._model,
                    contents=user,
                    config=types.GenerateContentConfig(
                        system_instruction=system,
                        response_mime_type="application/json",
                        response_json_schema=schema,
                        temperature=0,
                        max_output_tokens=max_tokens,
                    ),
                )
        except (genai.errors.APIError, httpx.HTTPError):
            raise DishLLMError("Gemini provider call failed") from None
        answer_text = response.text
        finish = response.candidates[0].finish_reason if response.candidates else None
        if self._directory is not None:
            if isinstance(answer_text, str):
                save_text(self._directory, answer_text)
            usage = getattr(response, "usage_metadata", None)
            save_json(
                self._directory,
                "response-metadata.json",
                {
                    "provider": "gemini",
                    "model": self._model,
                    "response_model": getattr(response, "model_version", None),
                    "finish_reason": finish,
                    "usage_metadata": usage.model_dump(mode="json") if usage is not None else None,
                },
            )
        if finish != "STOP":
            raise DishLLMError("Gemini returned incomplete output")
        return _parse_answer(answer_text)


class OpenAIJudge:
    """Adapt one non-retried OpenAI Responses call to Judge.complete()."""

    def __init__(self, api_key: str, model: str, directory: Path | None):
        self._api_key, self._model, self._directory = api_key, model, directory

    def complete(self, system: str, user: str, name: str, schema: dict, max_tokens: int) -> dict:
        from openai import APIError, OpenAI

        request: dict[str, Any] = {
            "model": self._model,
            "input": [
                {"role": "system", "content": system},
                {"role": "user", "content": user},
            ],
            "text": {
                "format": {
                    "type": "json_schema",
                    "name": name,
                    "strict": True,
                    "schema": schema,
                }
            },
            "reasoning": {"effort": "medium"},
            # GPT reasoning tokens count against this limit; the prior local pilot used 4096.
            "max_output_tokens": max(4096, max_tokens),
            "store": False,
        }
        if self._directory is not None:
            save_json(self._directory, "request.json", request)
        try:
            with OpenAI(api_key=self._api_key, max_retries=0, timeout=60.0) as client:
                response = client.responses.create(**request)
        except APIError as exc:
            # Inspect only fixed SDK fields; never persist or echo the error body.
            if getattr(exc, "status_code", None) in (400, 413, 422) and getattr(
                exc, "code", None
            ) in {"context_length_exceeded", "max_output_tokens", "token_limit_exceeded"}:
                raise ProviderTokenLimitError("OpenAI token limit reached") from None
            raise DishLLMError("OpenAI provider call failed") from None
        except httpx.HTTPError:
            raise DishLLMError("OpenAI provider call failed") from None
        answer_text = response.output_text
        if self._directory is not None:
            if isinstance(answer_text, str):
                save_text(self._directory, answer_text)
            save_json(
                self._directory,
                "response-metadata.json",
                {
                    "provider": "openai",
                    "model": self._model,
                    "response_model": getattr(response, "model", None),
                    "status": response.status,
                    "incomplete_details": response.incomplete_details.model_dump(mode="json")
                    if response.incomplete_details is not None
                    else None,
                    "usage": response.usage.model_dump(mode="json")
                    if response.usage is not None
                    else None,
                },
            )
        if response.status != "completed":
            if getattr(response.incomplete_details, "reason", None) == "max_output_tokens":
                raise ProviderTokenLimitError("OpenAI token limit reached")
            raise DishLLMError("OpenAI returned incomplete output")
        return _parse_answer(answer_text)


def _parse_answer(text: str | None) -> dict:
    """Distinguish malformed assistant content from provider/transport failure."""
    try:
        answer = json.loads(text or "")
    except (ValueError, TypeError):
        raise ProviderOutputError("assistant JSON is invalid") from None
    if not isinstance(answer, dict):
        raise ProviderOutputError("assistant JSON is not an object")
    return answer
