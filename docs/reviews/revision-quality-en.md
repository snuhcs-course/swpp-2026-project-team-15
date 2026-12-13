# Recipe Revision Quality: Gemini and GPT Judge Evaluation

2026-12-10 · Recomputed from saved judgments · No additional API calls

[한국어](revision-quality-ko.md) · [A–E rubric](revision-evaluation-rubric-v1.md) · [Performance](revision-performance-en.md) · [Human–Judge comparison](revision-judge-comparison-en.md)

## Overview

On the same revised responses, **Gemini gave Recipe Pass to 76.8% and GPT to 23.8%**.
GPT was particularly strict about change explanations (E), but more permissive about
refusal decisions (A). This is a **difference in judgments of identical Revision outputs**,
not evidence that either model is ground truth.

| Key results on matched valid cases | Gemini | GPT |
| --- | ---: | ---: |
| Revised Recipe Pass | 142/185 (76.8%) | 44/185 (23.8%) |
| Refusal A Pass | 408/439 (92.9%) | 429/439 (97.7%) |

Recipe Pass requires every applicable A–E criterion to pass; N/A is not relabeled as Pass.
Revisions and refusals assess different subjects and are not combined into one pass rate.

## 1. Cases and Judge configurations

Of **128 source recipes × six inventory profiles = 768 combinations**, both Judges
received the same **638 completed responses: 197 revised and 441 refused**.
The 23 unchanged cases and 107 Revision generation failures were excluded from Judge input.
Both Judges used the same binary A–E rubric, prompt, and output schema.

| Configuration | Gemini | GPT |
| --- | --- | --- |
| Direct-call model | `gemini-3.5-flash-lite` | `gpt-6-luna` |
| Generation/reasoning setting | temperature 0 | reasoning effort `medium` |
| Output cap | 1,800 tokens | 4,096: 419 valid cases / 8,192: 219 valid cases |

GPT used mixed output caps on different cases; no cap-related quality effect can be inferred.
Output caps and reasoning settings also differ between models, so this does not isolate
model effects. All recipe–inventory combinations went directly to the Runner, rather than
following the actual recommendation-tab exposure distribution.

## 2. Full evaluation status

This table summarizes **each Judge's full valid population**. The valid populations differ;
use the matched cases in the next section for direct comparison. Rejected means a Judge
output-contract violation, not a Revision quality Fail.

| Item | Gemini | GPT |
| --- | ---: | ---: |
| Selected cases | 638 | 638 |
| Final valid judgments | 624 | 638 |
| Final rejected / error / missing | 14 / 0 / 0 | 0 / 0 / 0 |
| Revised: valid / selected | 185/197 | 197/197 |
| Revised: Recipe Pass / Fail | 142 / 43 | 48 / 149 |
| Revised: Recipe Pass rate among valid judgments | 76.8% | 24.4% |
| Refusal: valid / selected | 439/441 | 441/441 |
| Refusal: A Pass / Fail | 408 / 31 | 431 / 10 |
| Refusal: A Pass rate among valid judgments | 92.9% | 97.7% |

Gemini's 76.8% is conditional on **185 valid judgments**, not all 197 revised responses.
No scores were imputed for its 12 rejected revised and two rejected refusal judgments.
GPT judged those 14 cases validly, but its judgments do not replace Gemini's missing judgments.

## 3. Matched A–E comparison

Compare the **624 cases valid for both models (185 revised, 439 refused)**.
Criterion rates below cover the 185 revised cases and use **Pass / (Pass + Fail)**,
excluding N/A. Neither Judge used deferred. For refusals, only A was scored and B–E were N/A.

| Revised-response criterion | Gemini Pass / scored | GPT Pass / scored |
| --- | ---: | ---: |
| A Revision/refusal decision | 174/185 (94.1%) | 164/185 (88.6%) |
| B Ingredient omission/substitution suitability | 161/181 (89.0%) | 123/185 (66.5%) |
| C Cooking adjustments following ingredient changes | 148/175 (84.6%) | 105/182 (57.7%) |
| D Internal consistency of the final recipe | 154/185 (83.2%) | 109/185 (58.9%) |
| E User-visible change explanations | 176/185 (95.1%) | 77/185 (41.6%) |

Gemini marked four B and ten C items N/A; GPT marked three C items N/A, producing
different scored denominators. Gemini's most frequent revised-response Fails were D and C;
GPT's were E. A response can fail multiple criteria, so criterion Fail counts must not be
summed as counts of defective responses.

<details>
<summary>Pass / Fail / N/A counts for all valid revised judgments</summary>

These are each Judge's full revised population, not the matched subset (Gemini 185, GPT 197).

| Criterion | Gemini Pass / Fail / N/A | GPT Pass / Fail / N/A |
| --- | ---: | ---: |
| A | 174 / 11 / 0 | 171 / 26 / 0 |
| B | 161 / 20 / 4 | 129 / 68 / 0 |
| C | 148 / 27 / 10 | 113 / 81 / 3 |
| D | 154 / 31 / 0 | 115 / 82 / 0 |
| E | 176 / 9 / 0 | 81 / 116 / 0 |

</details>

## 4. Comparison by inventory profile

Again, only the **185 matched valid revised cases** are compared. Profiles produced
different sets of revised recipes; rate differences do not establish ingredient-availability
effects or a ranking of profile quality.

| Profile | All revised | Matched valid revised | Gemini Recipe Pass | GPT Recipe Pass |
| --- | ---: | ---: | ---: | ---: |
| Basic | 25 | 24 | 16/24 (66.7%) | 5/24 (20.8%) |
| Pantry | 23 | 19 | 14/19 (73.7%) | 3/19 (15.8%) |
| Vegetable | 24 | 22 | 20/22 (90.9%) | 6/22 (27.3%) |
| Protein | 34 | 32 | 23/32 (71.9%) | 8/32 (25.0%) |
| Sauce-limited | 44 | 41 | 29/41 (70.7%) | 8/41 (19.5%) |
| Balanced | 47 | 47 | 40/47 (85.1%) | 14/47 (29.8%) |
| Total | 197 | 185 | 142/185 (76.8%) | 44/185 (23.8%) |

## 5. Where do the Judges disagree?

| Recipe judgments on 185 matched revised cases | GPT Pass | GPT Fail |
| --- | ---: | ---: |
| Gemini Pass | 43 | 99 |
| Gemini Fail | 1 | 42 |

**99 cases passed only Gemini; one passed only GPT.** At the criterion level, there were
267 Gemini Pass/GPT Fail items and 44 in the opposite direction; for E, the counts were
99 and zero. Change explanations in revised responses are therefore a priority for Human review.

Across the 624 matched cases, **1,037/1,348 jointly scored A–E items (76.9%) agreed**;
binary correlation **MCC was 0.295**. Pass/Fail distinctions were partly associated,
but disagreement limits the Judges' interchangeability. This is **inter-model agreement**,
not accuracy against Human judgments. Including N/A gives 2,794/3,120 (89.6%) matching
labels, inflated by 1,756 shared N/A labels from refusals' B–E criteria.

Examples flagged by Gemini included missing-object instructions after cheese removal,
a remaining instruction to add fried mushrooms after mushroom removal, and an explanation
claiming a kimchi substitution absent from the revised recipe. Some judgments also interpreted
criterion boundaries broadly, such as treating seasoning adjustments as D contradictions.
Neither these flags nor disagreement counts are confirmed counts of Revision defects.

## 6. Execution verification and limitations

Gemini received 638 responses; 14 were rejected. The first detected rules were D=N/A for
revised responses (six), inconsistency between C applicability and required_adjustments
(six), and A reasons exceeding the schema length limit (two). These were neither API errors
nor Revision Fails and were not automatically repaired or re-evaluated.
GPT made **640 calls: 638 valid judgments and two output-cap failures**. Both failed
attempts were preserved and their cases succeeded in subsequent runs. Verification checked
source SHA-256, original observations, request payloads, prompt/schema/model/cap identities,
and agreement between revalidated raw responses and saved judgments.

In the [96-case Human comparison](revision-judge-comparison-en.md), Gemini was more
permissive and GPT stricter than the Human evaluator.

| Metric on the Human comparison sample | Gemini | GPT |
| --- | ---: | ---: |
| Human–Judge Pass/Fail agreement | 235/317 (74.1%) | 266/320 (83.1%) |
| Human–Judge MCC | 0.243 | 0.637 |
| Human Pass labeled Fail by Judge | 19 | 44 |

GPT agreed better with Human judgments but also produced more excess Fails. These results
do not generalize automatically to all 638 cases or make either Judge's pass rate an estimate
of Human-rated quality. In particular, Gemini's high E pass rate does not establish sufficient
explanation quality: it missed 23 of 25 Human E Fails.

The Human comparison used a selected sample and excluded four source-defect cases;
this full aggregation retains them. The rubric evaluates explicit inherited contradictions
under D but does not automatically exclude defective source inputs. Source recipes also repeat
across inventory conditions, so samples are not fully independent. Report these as
**Judge-specific quality assessments**, not overall service success, actual cookability, or
confirmed defect rates. Saved judgments, Human labels, and original experiments were unchanged.
