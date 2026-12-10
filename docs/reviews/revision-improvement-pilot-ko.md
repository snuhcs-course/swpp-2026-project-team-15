# Revision 개선 Pilot: 재료 형태 반영

2026-12-10 · 기존 실행 결과 정리 · 추가 API 호출 없음

## 결론

**이번 prompt-only Candidate에서 개선 효과는 확인하지 못했다.**
마늘볶음밥·양배추샐러드의 통마늘 관련 지시가 그대로 남았고, 크림파스타는
Candidate에서 검증 실패가 발생했다. 현재 결과로 서비스 반영을 정당화하지 않는다.
이는 작은 탐색 Pilot의 결과이지, 프롬프트 개선 전반이 효과 없다는 결론은 아니다.

## 가설과 변경

**가설:** 보유 재료의 형태에 맞춰 재료명과 조리 과정을 수정하도록 명시하면,
다진마늘만 있는데 통마늘·편마늘을 요구하는 문제를 줄일 수 있다.

Baseline의 한 문장만 아래처럼 교체했다. 실제 서비스 파일을 바꾸지 않고
연구용 실행 프로세스에만 Candidate를 적용했다.

| 구분 | 문구 |
| --- | --- |
| Baseline | The ingredient list and the steps must agree. |
| Candidate | The ingredient list and steps must agree with each other and the available ingredient forms; when a supplied form differs from the source, use that supplied name and adapt preparation and cooking actions to it. |

입력 레시피·보유 재료·기본 양념·schema·validator·재요청 정책은 고정했다.
모델은 OpenRouter `google/gemini-2.5-flash-lite`, temperature 0, 출력 상한 4,096토큰이다.
Judge의 성능이 아닌 **Revision 생성 결과**를 비교하는 실험이다.

## 실험 구성

기존 서비스 평가에서 문제가 확인된 서로 다른 원본 레시피 3개와,
기존 Human 평가에서 A–E가 Pass였던 대조 레시피 3개를 선정했다.
동일한 6개 입력을 Baseline과 Candidate에서 각각 새로 1회 실행했다(총 12건).
과거 생성 결과와 Candidate만 비교한 것이 아니라, Baseline도 새로 생성했다.

| 역할 | 사례 | 새 Baseline과 Candidate에서 관측한 차이 |
| --- | --- | --- |
| 문제 사례 | 마늘볶음밥 | 둘 다 깐마늘 5개와 다지기·편썰기 지시를 유지. 목표 문제 미해소 |
| 문제 사례 | 양배추샐러드 | 둘 다 통마늘 4알을 다지는 지시 유지. 목표 문제 미해소 |
| 문제 사례 | 크림파스타 | Baseline은 revised지만 통마늘 손질 지시 등이 남음. Candidate는 최초·재요청 모두 `main_dropped`로 최종 검증 실패 |
| 대조 사례 | 김치비빔밥 | Candidate가 햄을 추가하고 대체·생략 설명을 함께 생성. 변경 설명의 정합성은 Human 재검토 필요 |
| 대조 사례 | 두부김치 | 최종 재료·단계·tips 동일, 변경 설명 일부 차이 |
| 대조 사례 | 김치볶음밥 | 최종 재료·단계·tips 동일, 변경 설명 일부 차이 |

대조 사례의 과거 Pass는 선정 근거이며 **새로 생성된 응답의 Pass를 보장하지 않는다.**
크림파스타에는 요리 정체성·소스 관련 문제도 섞여 있어 형태 문제만의 효과를 분리하기 어렵다.

## 실행 결과

| 항목 | Baseline | Candidate |
| --- | ---: | ---: |
| 실행 case 수 | 6 | 6 |
| revised / check_failed | 6 / 0 | 5 / 1 |
| 모델 요청 / 실제 HTTP 시도 | 6 / 6 | 7 / 7 |
| 검증 후 재요청 | 0 | 1 |
| API 오류 / 응답 파싱 오류 / HTTP 429 | 0 / 0 / 0 | 0 / 0 / 0 |
| HTTP 재시도 | 0 | 0 |

총 HTTP 시도는 13회로 승인 상한 72회 이내였다. metadata·observation·summary와
실제 전송 prompt, 입력 일치·해시·시도 수를 검증했고 실패 기록도 보존했다.
`revised`는 구조적 검증을 통과한 응답이지 품질 Pass를 뜻하지 않는다.
새 응답의 Human A–E 평가표는 비워 두었고 Judge도 호출하지 않았으므로,
**Human 품질 통과율이나 통계적 개선량은 산출하지 않는다.**

## 효과를 확인하지 못한 이유와 한계

실행 전 입력을 확인했을 때, 모델에는 원본의 깐마늘·통마늘이 `assumed`로 전달됐지만
기본 양념의 실제 이름인 **다진마늘은 별도 보유 목록으로 전달되지 않았다.**
즉, 실험 설정에는 보유 형태가 있어도 실제 요청에는 그 차이를 판단할 정보가 부족했다.
Candidate는 입력 정보를 추가하지 않았으므로 이 한계를 해결하지 못했다.
기존 prompt의 원본·보유 목록 재료명 복사 지침도 그대로 유지했다.

따라서 관측된 미해소가 prompt 문구의 무효과 때문인지, 입력 정보 부족 때문인지
이 실험만으로 분리할 수 없다. Candidate의 검증 실패는 회귀 가능성을 보여 주지만,
6건·각 1회·고정 순서 실행이므로 일반적인 실패율 증가나 인과 효과로 단정하지 않는다.

후속 개선을 한다면 문구를 더 추가하기 전에 **실제 요청에서 보유 형태 정보를 식별할 수 있는지**를
먼저 확인해야 한다. 이후에도 동일 입력의 전후 비교와 정상 대조군, 독립 Human 검토가 필요하다.
이번 정리에서는 추가 구현·호출·품질 라벨 변경·서비스 반영을 하지 않았다.
