# Recipe Revision Quality: Gemini Judge Evaluation

2026-12-10 · Recomputed from saved Gemini judgments · No additional API calls

[한국어](revision-quality-gemini-ko.md)

## Overview

Gemini rated **142/185 valid judgments of revised responses (76.8%)** as passing all
applicable criteria. Most flagged issues concerned cooking adjustments and internal
consistency. In the 96-case Human comparison, Gemini was more lenient than the Human
evaluator; this percentage should not be interpreted as a Human-rated quality pass rate.

## Scope

From the **768 combinations** of 128 source recipes and six inventory profiles in the
[performance report](revision-performance-en.md), **638 responses** were evaluated:
197 revised and 441 refused. The Judge used direct Gemini `gemini-3.5-flash-lite`,
temperature 0, a 1,800-token output cap, and the
[binary A–E rubric](revision-evaluation-rubric-v1.md) (Korean).
The 23 unchanged cases and 107 Revision generation failures were excluded from Judge input.

All combinations were passed directly to the Runner. This does not measure the actual
recommendation-tab distribution or overall app success rate. Source recipes repeat
across inventory conditions.

## Key results

- Of **185 valid judgments of revised responses, 142 (76.8%)** were Recipe Pass;
  the other 43 failed at least one applicable criterion.
- Of **439 valid judgments of refusals, 408 (92.9%)** were A Pass and 31 were A Fail.
  This is Gemini's assessment of refusal decisions and reasons, not Human agreement.
- Among revised responses, **D internal consistency (31 Fails)** and **C cooking
  adjustments (27 Fails)** had the most Fails. A response can fail multiple criteria;
  criterion-level Fail counts must not be summed as a count of defective responses.

| Revision response | Selected | Valid judgments | Judge rejected | Results among valid judgments |
| --- | ---: | ---: | ---: | --- |
| revised | 197 | 185 | 12 | Recipe Pass 142 / Fail 43 |
| refused | 441 | 439 | 2 | A Pass 408 / Fail 31 |
| Total | 638 | 624 | 14 | Interpret revisions and refusals separately |

**76.8% is provisional and conditional on a valid judgment.** Twelve of the 197 revised
responses lack a valid quality judgment, so it is not the final pass rate over all
revised responses. Recipe Pass requires every applicable A–E criterion to pass;
N/A is not relabeled as Pass. Overall A Pass was 582/624 (93.3%), but the large number
of refusals makes separate reporting by response status important.

## Criterion-level results for revised responses

Each rate uses Pass / (Pass + Fail). N/A is excluded from that denominator; there
were no deferred judgments. The 12 rejected judgments of revised responses receive
no imputed criterion scores.

| Criterion | Pass | Fail | N/A | Pass rate among scored items |
| --- | ---: | ---: | ---: | ---: |
| A Revision/refusal decision | 174 | 11 | 0 | 94.1% |
| B Ingredient omission/substitution suitability | 161 | 20 | 4 | 89.0% |
| C Cooking adjustments following ingredient changes | 148 | 27 | 10 | 84.6% |
| D Internal consistency of the final recipe | 154 | 31 | 0 | 83.2% |
| E User-visible change explanations | 176 | 9 | 0 | 95.1% |

For the 439 valid refusal judgments, only A was evaluated; B–E were all N/A.
Among revised responses, 22 failed both C and D. This is consistent with missing
adjustments leaving stale instructions or contradictions, but is not a Human-verified
finding that the Judge's reasons were correct.

Examples flagged by Gemini included instructions with missing objects after cheese
was removed from an omelette, a remaining instruction to add fried mushrooms after
mushrooms were removed from porridge, and a change explanation claiming a kimchi
substitution not present in the revised recipe. Some judgments also interpreted
criterion boundaries broadly, such as treating soy-sauce concentration/seasoning
issues as D contradictions. These flags are not confirmed counts of Revision defects.

## Revised responses by inventory profile

These are also provisional rates among valid judgments. Different profiles produced
different sets of revised recipes, so differences do not establish a causal effect
of ingredient availability or a ranking of profile quality.

| Profile | All revised | Valid judgments | Rejected | Recipe Pass / valid judgments |
| --- | ---: | ---: | ---: | ---: |
| Basic | 25 | 24 | 1 | 16/24 (66.7%) |
| Pantry | 23 | 19 | 4 | 14/19 (73.7%) |
| Vegetable | 24 | 22 | 2 | 20/22 (90.9%) |
| Protein | 34 | 32 | 2 | 23/32 (71.9%) |
| Sauce-limited | 44 | 41 | 3 | 29/41 (70.7%) |
| Balanced | 47 | 47 | 0 | 40/47 (85.1%) |
| Total | 197 | 185 | 12 | 142/185 (76.8%) |

## Judge failures and limitations

All 638 responses were received, but **14 violated the output contract** and were
rejected. The first detected rules were D=N/A for revised responses (6), inconsistency
between C applicability and the required_adjustments list (6), and A reasons exceeding
the schema length limit (2). These are neither Revision quality Fails nor API errors.
They were not automatically repaired or re-evaluated.

In the [96-case Human comparison](revision-judge-comparison-en.md), Gemini's Pass/Fail
agreement was 74.1%, MCC was 0.243, and Human Fail detection was 23/86 (26.7%). Among
the 56 revised responses in that sample, Recipe Pass was 37.5% for the Human evaluator
and 73.2% for Gemini. **The present 76.8% is a Gemini-rated pass rate, not an estimate
of Human-rated quality.** In particular, E's high pass rate does not establish that
explanation quality is sufficient: Gemini missed 23 of 25 Human E Fails in the
comparison sample. That selected, stratified sample does not justify applying its
error rates directly as a numerical correction to the full results.

The Human comparison excluded four cases with defective source recipes; the full
Gemini aggregation here retains them. The populations therefore differ. The current
rubric evaluates explicit contradictions inherited from the original under D, but
does not independently classify and exclude defective source inputs. Detecting a
source defect and excluding its case are separate decisions; saved judgments and
exclusions were not changed for this analysis.

## Pending GPT comparison

GPT results will be added after completion and saved-evidence verification, using the
same 638 source cases. No provisional GPT quality scores are reported here. The first
419 accepted GPT judgments used a 4,096-token cap; the remaining 219 cases are being
evaluated with an 8,192-token cap. Model, prompt, rubric, and medium reasoning effort
remain unchanged. The aggregate must disclose this mixed-cap configuration and retain
failed-attempt records separately.

The final comparison will report selected/valid/rejected/error/missing counts,
Recipe Pass and Fail among valid revised judgments, A Pass and Fail among valid
refusal judgments, and A–E Pass/Fail/N/A/deferred counts. Model-to-model agreement
will use matched sources with valid judgments from both models; it is separate from
the existing 96-case Human–Judge agreement and MCC analysis. Different evaluation
completion rates must not be mistaken for quality differences.
