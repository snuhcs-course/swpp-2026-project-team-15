# Recipe Revision Execution Performance

2026-12-10 · Recomputed from saved Runner results

[한국어](revision-performance-ko.md)

## Overview

Across the 483 initial cases that invoked the model, Revision latency was **2.671 seconds
at p50 and 9.034 seconds at p95**. Validation-triggered re-asks occurred in 30.0% of
these cases. After separate reruns of transport failures, 107/768 cases (13.9%) still
failed. These are operational measurements, not recipe-quality scores.

## Experimental setup

The experiment used a server snapshot of **128 source recipes × six inventory profiles
× one execution per combination = 768 cases**. Profiles were basic, pantry, vegetable,
protein, sauce-limited, and balanced. Inventory specified presence, not quantity.
Profile ingredients and the ten shared staples/water items are listed in the
[experimental setup](revision-judge-comparison-en.md#experimental-setup).

The collection used Baseline `a2fd094` and OpenRouter `google/gemini-2.5-flash-lite`,
temperature 0, with a 4,096-token output cap. Every combination was passed directly to
the Revision Runner without recommendation ranking or filtering. The results therefore
do not measure recommendation-tab or end-to-end app performance.

## Latency

The headline population is the **483 initial cases that actually invoked the model**,
separate from the full population including 285 cases with no model call. Failures and
validation-triggered re-asks are included.

| Population | Cases | Revision p50 / p95 | Observed wall p50 / p95 |
| --- | ---: | ---: | ---: |
| Initial cases invoking the model | 483 | **2.671 / 9.034 s** | 3.936 / 10.702 s |
| All initial cases | 768 | 0.997 / 8.286 s | 2.185 / 10.050 s |
| Separate transport-failure reruns | 25 | 3.215 / 8.098 s | 3.730 / 9.047 s |

Revision time includes preparation, validation, and re-asks, but excludes checkpoint
persistence overhead. Observed wall time also includes checkpoint persistence within
each case. Neither measures the full app response time or a single HTTP generation.
p50 is the median; p95 is the 95th percentile. Percentiles were calculated by linear
interpolation over pooled observations, not by averaging profile-level percentiles.
Fast failures can lower latency statistics because failures remain included.

## Requests, tokens, and cost

Resource accounting includes **768 initial observations + 25 separate transport reruns
= 793 observations**. Usage from the initial failures replaced by rerun results was
not discarded. Judge evaluation resources are excluded.

| Metric | Result |
| --- | ---: |
| Model requests, including validation-triggered re-asks | **663** — 628 initial + 35 in reruns |
| HTTP attempts | **663** |
| Validation-triggered re-asks | **155** — 145 initial + 10 in reruns |
| Initial model-invoking cases requiring a re-ask | **145/483 = 30.0%** |
| HTTP 429 responses / automatic retries | 0 / 0 |
| Known provider-reported input tokens | **916,986** |
| Known provider-reported output tokens | **548,721** |
| Known provider-reported cost subtotal | **$0.30868221** |

A validation-triggered re-ask is an additional model request after the server validator
finds a problem in the returned revision and sends feedback asking for a correction,
such as removing an unavailable ingredient. The 155 re-asks are distinct from HTTP
automatic retries and separate reruns of transport failures.

Usage and cost are unknown for 26 API-error observations, so the token and cost figures
are known subtotals, not complete totals. The 285 cases with no model call are separate
from these unknown-usage observations. Cached/reasoning tokens were not added again
to input/output totals.

## Outcomes and failures

Only the pantry profile's 25 transport failures were rerun, once each in a separate
run. Final outcomes replace those 25 initial results with their rerun results for the
**same 768 combinations**. Length-limit and validation failures were not rerun.

| Outcome | Initial | After transport reruns | Share of final 768 |
| --- | ---: | ---: | ---: |
| `revised` | 186 | **197** | 25.7% |
| `refused` | 432 | **441** | 57.4% |
| `unchanged` | 23 | 23 | 3.0% |
| `check_failed` | 71 | **75** | 9.8% |
| `response_error` | 30 | **31** | 4.0% |
| `api_error` | 26 | **1** | 0.1% |
| Total | 768 | 768 | 100.0% |

Final failures totaled **107/768 (13.9%)**. The last recorded violation codes for the
75 validation failures were unavailable-ingredient mentions (35), missing change
explanations (16), unavailable ingredients used (15), main ingredients dropped (5),
and invalid references (4). These are the saved validator's classifications.
All 31 response errors had `finish_reason=length` in their final HTTP response.

## Interpretation and quality evaluation

Median processing time for model-invoking cases was approximately 2.7 seconds, but
approximately 30% required a validation-triggered re-ask. The observed operational
improvement opportunities are the 75 validation failures and 31 output-length failures.
These counts alone do not determine whether or how the validator or model should change.

The 197 revised responses are not 197 quality Passes, and the 441 refusals are not
441 failures. Revision quality and refusal appropriateness require separate A–E
evaluation. Their combined **638 cases** form the input population for the
[Gemini quality analysis](revision-quality-gemini-en.md). Judge rejected outputs,
N/A, and deferred are not counted as quality Pass labels.
