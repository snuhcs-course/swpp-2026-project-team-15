# Recipe Revision Evaluation: Human, Gemini, and GPT

2026-12-09 · Binary A–E rubric · Experimental results

[한국어판](revision-judge-comparison-ko.md)

[Binary A–E evaluation rubric (Korean)](revision-evaluation-rubric-v1.md)

## Main findings

Human, Gemini, and GPT evaluated the same 96 service Revision outcomes. **In this sample, GPT detected more Human-labeled failures, but it also failed more items that Human passed.** Gemini missed many failures.

| Against Human labels                    | Gemini 3.5 Flash-Lite |      GPT-6 Luna |
| --------------------------------------- | --------------------: | --------------: |
| Pass/Fail agreement (both sides scored) |       235/317 (74.1%) | 266/320 (83.1%) |
| Binary correlation (MCC)                |                 0.243 |           0.637 |
| Human Fails detected                    |         23/86 (26.7%) |   76/86 (88.4%) |
| Human Fails missed as Pass              |                    63 |              10 |
| Human Passes flagged Fail               |                    19 |              44 |
| Exact label agreement including N/A     |       395/480 (82.3%) | 426/480 (88.8%) |

Among 56 revised recipes, all applicable A–E criteria passed for **21/56 (37.5%) by Human**, 41/56 (73.2%) by Gemini, and 11/56 (19.6%) by GPT. Gemini was more permissive than Human; GPT was stricter.

| Criterion                         | Human Fails | Gemini: scored agreement / MCC | GPT: scored agreement / MCC | Gemini: missed Fail / false Fail | GPT: missed Fail / false Fail |
| --------------------------------- | ----------: | -----------------------------: | --------------------------: | -------------------------------: | ----------------------------: |
| A Revise/refuse decision          |           9 |                  84/96 · 0.264 |               91/96 · 0.679 |                            6 / 6 |                         3 / 2 |
| B Ingredient choice               |          19 |                  37/55 · 0.181 |               44/56 · 0.570 |                           15 / 3 |                         3 / 9 |
| C Cooking adjustment              |          18 |                  41/54 · 0.423 |               46/56 · 0.663 |                           10 / 3 |                         1 / 9 |
| D Internal consistency            |          15 |                  40/56 · 0.240 |               41/56 · 0.488 |                            9 / 7 |                        2 / 13 |
| E User-visible change explanation |          25 |                  33/56 · 0.214 |               44/56 · 0.621 |                           23 / 0 |                        1 / 11 |

For E, Gemini missed 23 of the 25 Human Fails. GPT missed one, but marked 11 Human Passes as Fail. The models agreed with each other on only 217/317 jointly scored cells (68.5%; MCC 0.290).

## Experimental setup

A frozen snapshot of **128 recipes stored on the server** was paired with each of six synthetic ingredient inventories. The unit of analysis was therefore **768 recipe × inventory cases (one run each)**, not 768 distinct dishes. Each combination was sent directly to the Revision Runner, without recommendation-tab ranking or filtering. Inventories specified ingredient **presence**, not quantities.

| Inventory profile | Explicitly owned ingredients |
| --- | --- |
| Basic | Cooked rice, eggs, tofu, kimchi |
| Pantry | Cooked rice, kimchi, instant ramen, spaghetti, canned tuna, ham, fish cakes, dried seaweed, frozen shrimp |
| Vegetable | Cooked rice, kimchi, tofu, cabbage, carrots, onion, green onion, potatoes, zucchini, eggplant, spinach, cucumber, enoki mushrooms |
| Protein | Cooked rice, kimchi, eggs, pork, beef, chicken, shrimp, canned tuna, onion, green onion |
| Sauce-limited | Cooked rice, kimchi, spaghetti, sliced bread, eggs, tofu, pork, shrimp, onion, green onion, carrots, cabbage, tomatoes, potatoes, zucchini |
| Balanced | Sauce-limited inventory plus canned tuna, dried seaweed, gochujang, vinegar, oyster sauce, mayonnaise, tomato sauce, cheese, butter |

In addition, **ten staples including water** were **assumed available** in every profile: soy sauce, red pepper flakes, ground sesame seeds, minced garlic, water, sugar, salt, cooking oil, sesame oil, and black pepper. Thus “sauce-limited” does not mean these ten staples were unavailable.

The Baseline Revision used the same code, prompt, and model (OpenRouter `google/gemini-2.5-flash-lite`, temperature 0, 4,096 maximum tokens) throughout. Only 25 Pantry transport errors were retried in a separate run; their original records were retained. The final selected outcomes were **197 `revised`**, **441 `refused`**, 23 `unchanged`, and 107 failures. The **638 completed `revised`/`refused` cases** were eligible for Judge input; whether the revisions or refusals were appropriate was assessed separately.

Gemini judged all 638 eligible cases with the frozen binary A–E rubric: **624 valid judgments** and 14 output-contract `rejected` cases. The 100 Human-review cases were stratified by inventory profile and `revised`/`refused` outcome from those 624 valid judgments: ten revised cases per profile (**60**), plus seven refusals from each of Basic, Pantry, Vegetable, and Protein and six from each of Sauce-limited and Balanced (**40**). Within each stratum, a fixed-seed SHA-256 ordering selected cases; Judge Pass/Fail labels were not used for selection. Four cases with defective original recipes were excluded, leaving **96 matched cases (56 revised, 40 refused; 70 distinct source recipes)** for Human–Gemini–GPT comparison. This report's GPT comparison is limited to those 96 cases. The subsequently completed GPT evaluation of all 638 cases and inter-model comparison are documented separately in the [Revision quality report](revision-quality-en.md). Human-comparison figures here remain unchanged.

## Scope and interpretation

Four of the 100 Human-selected cases were excluded from scoring because their original recipes were defective. The remaining 96 cases cover 70 recipes: 56 `revised` and 40 `refused`. All three evaluations used identical observations.

MCC treats `Fail` as the positive class. It is a correlation coefficient (-1 to +1) describing the association between Human and Judge Pass/Fail decisions on the same items. In this sample, GPT's 0.637 indicates that it distinguished Human Passes from Fails in a fairly similar direction, whereas Gemini's 0.243 indicates a weaker association. Pass/Fail agreement and MCC include only cells scored by both raters. Agreement including N/A can be inflated because B–E are N/A for the 40 refusals. Gemini marked B N/A in one revised case and C N/A in two revised cases that Human scored, so the scored denominators also differ.

**Limitations:** The 96 cases were selected from Gemini-valid results, and a recipe can occur under multiple inventory profiles. Human labels were not tested for inter-rater reliability. These numbers therefore do not establish Judge accuracy or pass rates across the full service population. A larger sample reflecting real recipe/inventory frequencies and Human review of disagreements are needed before broader claims.
