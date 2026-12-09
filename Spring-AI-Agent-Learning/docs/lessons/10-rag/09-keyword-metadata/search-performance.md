# 10-9 보충. 조건을 맞춰 Qdrant 검색 시간 비교하기

**학습 목표** 필터 포함 전후의 검색 시간을 비교할 때 무엇을 같은 조건으로 유지해야 하는지 이해합니다.

검색 시간을 비교하려면 같은 질문, 같은 질문 벡터, 같은 반환 상한으로 실행합니다.<br>
이 보충 실습은 질문 임베딩을 미리 계산해 네트워크 지연의 변동을 줄입니다.<br>
문서가 늘어났을 때의 검색 시간을 관찰하며, 찾은 정책의 정확도는 별도 기준으로 평가합니다.

[10-9 기본 교재](../09-keyword-metadata.md) · [보충 모듈의 준비 안내](../../../../labs/10-09-keyword-metadata-extra/README.md#준비)

## 비교 조건과 실행

[별도 비교 테스트(Lesson09KeywordSearchPerformanceOpenAiLiveTest)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09KeywordSearchPerformanceOpenAiLiveTest.java)는 기존 `Lesson09PolicySearchService`의 두 검색 메서드를 그대로 호출합니다.<br>
AOP가 메서드 실행 전후의 시간을 수집하므로 측정 코드를 검색 메서드 안에 넣지 않습니다.<br>
비교 조건은 **같은 질문 벡터와 `topK=4`**입니다.<br>
질문 벡터는 측정 전에 실제 OpenAI로 한 번 생성합니다.<br>
측정 중에는 테스트용 AOP가 이 벡터를 반환하므로 임베딩 API 통신이 발생하지 않습니다.

> [!TIP]
> **[💡 참고] 검색 구현은 같고, 질문 벡터를 준비하는 시점만 다릅니다.**
>
> 기존 서비스의 검색·필터·응답 변환은 그대로 실행합니다.<br>
> 시간에는 Qdrant 왕복 통신과 Spring AI 처리, 준비한 벡터를 조회하는 시간이 포함됩니다.<br>
> Qdrant 서버 내부의 순수 연산 시간만을 뜻하지는 않습니다.

> [!WARNING]
> **[⚠️ 주의] 비교 전용 컬렉션 초기화와 추가 임베딩 비용**
>
> 시작할 때 `learning10_keyword_search_performance` 컬렉션을 삭제·재생성합니다.<br>
> 보충 모듈의 정책 8개 외에 더미 문서 1,000개도 실제 OpenAI로 임베딩하므로 추가 API 사용량이 발생합니다.<br>
> 이 초기화는 성능 측정 전용 컬렉션에 적용합니다.

더미 문서는 전시관 좌석·화분 관리·안내 방송 등 서로 다른 주제·장소·안내 문구를 조합해 만듭니다.<br>
이 문구는 검색 부하 비교를 위한 배경 자료이며 실제 업무 규칙이 아닙니다.<br>
[더미 정책 생성 코드(DummyPolicyDocuments)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/DummyPolicyDocuments.java)는 재현 가능한 난수로 문구를 생성하고, `keywords`에는 `[배경, 참고]`를 직접 지정합니다.<br>
더미마다 채팅 모델로 키워드를 추출하지 않으며, 반품 후보에는 들어가지 않습니다.

질문은 “상품이 불량이면 돌려보내는 비용은 누가 부담하나요?”입니다.<br>
측정 전에 질문을 한 번 임베딩하고, 이후 두 검색 메서드에 같은 질문을 전달합니다.<br>
Spring AI의 질문 임베딩 호출에는 미리 만든 벡터를 반환합니다.<br>
기본 8개일 때 먼저 측정하고, 더미를 실제 임베딩해 적재한 뒤 총 1,008개에서 다시 측정합니다.<br>
정책 문서를 준비하고 임베딩·적재하는 시간과, 질문 벡터를 미리 생성하는 시간은 검색 시간에 포함하지 않습니다.

| 측정 방식 | Qdrant 요청 수 | 하는 일 |
|---|---|---|
| ① 단순 벡터 검색 | 1회 | 전체 문서에서 질문과 가까운 상위 4개 검색 |
| ③ 키워드 필터+벡터 한 요청 | 1회 | `keywords`의 `반품` 조건과 질문 벡터를 같은 검색 요청에 전달 |

두 방식 모두 Qdrant에 검색 요청을 한 번 보냅니다.<br>
필터를 추가한 경우 Qdrant가 `반품` 키워드가 있는 문서에서 검색합니다.<br>
출력은 보충 모듈의 키워드 추출 실습과 같은 방식으로 ①과 ③을 표시합니다.

각 데이터 크기에서 ①·③을 차례로 비교합니다.<br>
각 방식은 10회 미리 실행한 뒤 100회의 시간을 수집합니다.<br>
미리 실행하는 10회는 처음 연결을 준비하는 등의 작업이 측정에 미치는 영향을 줄이기 위한 것입니다.<br>
이 10회의 시간은 통계에서 제외합니다.<br>
출력의 **중앙값**은 측정값의 가운데 값이고, **p95**는 측정값의 약 95%가 그 이하인 시간입니다.<br>
두 방식 모두 서비스 메서드 진입부터 결과 반환까지 측정합니다.<br>
질문 임베딩은 준비한 벡터를 재사용하며, 두 방식 모두 Qdrant 검색 요청은 한 번입니다.

현재 성능 실험 메서드는 API 비용을 줄이기 위해 `@Test`가 주석 처리되어 있습니다.<br>
아래 명령은 해당 테스트를 수동으로 활성화한 경우에만 실행합니다.

```bash
./gradlew :Spring-AI-Agent-Learning:labs:10-09-keyword-metadata-extra:test --tests '*Lesson09KeywordSearchPerformanceOpenAiLiveTest' --rerun
```

출력에서 문서 수 `8 → 1,008`, 반품 후보 수 `4`, 방식별 중앙값·p95, 검색 1위를 확인합니다.<br>
검색을 실행하는 코드와 시간을 측정하는 코드는 다음처럼 나눠져 있습니다.

| 코드 | 담당하는 일 |
|---|---|
| [정책 검색 서비스(Lesson09PolicySearchService)](../../../../labs/10-09-keyword-metadata-extra/src/main/java/com/example/ailearning/l10keywords/lesson09_keywords/Lesson09PolicySearchService.java) | 기본 실습과 성능 비교에서 공통으로 사용하는 두 검색 메서드 |
| [검색 시간 측정 AOP(SearchPerformanceAspect)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/measurement/SearchPerformanceAspect.java) | 준비 실행·반복 실행, AOP로 시간 수집, 중앙값·p95 계산 |
| [질문 임베딩 재사용 코드(QuestionEmbeddingCache)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/measurement/QuestionEmbeddingCache.java) | 측정 전에 질문을 실제 임베딩하고, 비교 중에만 그 벡터 재사용 |
| [Qdrant 검색 시간 비교 코드(QdrantSearchBenchmark)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/QdrantSearchBenchmark.java) | 문서 추가 전후의 비교 순서와 결과 구성 |
| [정책 검색 결과 출력 코드(PolicySearchPrinter)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/PolicySearchPrinter.java) | 검색 결과와 성능 비교 표 출력 |

AOP는 메서드 실행 전후에 측정 같은 부가 기능을 적용하는 Spring 기능입니다.<br>
테스트의 Aspect에서 기존 검색 서비스의 세 메서드를 측정 대상으로 지정합니다.<br>
검색 메서드는 검색 결과만 반환하며, 직접 시간을 재거나 검색을 반복하지 않습니다. [Spring AOP 공식 설명](https://docs.spring.io/spring/reference/core/aop/ataspectj.html)

### 🔽 검색 메서드와 AOP가 연결되는 부분

<details>
<summary><strong>👉 클릭하여 검색 코드와 측정 코드의 역할 펼치기</strong></summary>

`SearchPerformanceAspect`의 아래 조건은 `Lesson09PolicySearchService`에서 이름이 `search`로 시작하는 public 메서드를 선택합니다.<br>
현재 두 검색 메서드가 모두 이 조건에 해당합니다.

```java
@Around("execution(public * com.example.ailearning.l10keywords.lesson09_keywords.Lesson09PolicySearchService.search*(..))")
```

비교 진행 코드에서는 기존 메서드를 전달합니다.

```java
var vectorSearch = performance.measure(settings.preparationCount(), settings.sampleCount(),
        () -> searchService.searchByVector(question, settings.topK()));
```

`SearchPerformanceAspect.measure(...)`가 준비 실행과 반복 실행을 진행합니다.<br>
실제 시간은 `@Around` 메서드가 검색 호출 전후에 수집합니다.<br>
준비 실행 중에는 시간을 기록하지 않고, 이후 100회의 측정값으로 중앙값과 p95를 계산합니다.

[검색 성능 테스트 설정(SearchPerformanceTestConfiguration)](../../../../labs/10-09-keyword-metadata-extra/src/test/java/com/example/ailearning/l10keywords/lesson09_keywords/support/SearchPerformanceTestConfiguration.java)이 기존 검색 서비스 빈에 측정 AOP를 연결합니다.<br>
이 테스트는 Spring이 측정 AOP로 감싼 검색 서비스 빈을 주입받습니다.<br>
두 검색 메서드는 키워드 추출 보충 실습과 같습니다.

질문 벡터는 `QuestionEmbeddingCache.prepare(question)`에서 실제 모델로 미리 생성합니다.<br>
비교 중 `EmbeddingModel.embed(String)`을 호출하면 테스트용 캐시 AOP가 같은 벡터를 반환합니다.<br>
정책 문서를 임베딩하는 일괄 호출은 모델에 그대로 전달합니다.<br>
비교를 마치면 `try` 블록이 캐시를 해제하므로, 이후 검색은 원래 모델을 다시 호출합니다.<br>
이 캐시는 성능 테스트 설정에서만 등록하며 운영 서비스에는 적용하지 않습니다.


**🔼 ============================= 검색과 AOP 연결 설명 끝**

</details>

테스트는 후보와 올바른 검색 결과가 유지되는지 검증하고, 특정 방식이 반드시 더 빠르다는 assertion은 두지 않습니다.<br>
두 방식 모두 같은 메타데이터 색인이 있는 컬렉션을 사용하므로, 이 실험은 색인 생성 유무가 아니라 **키워드 필터 사용에 따른 차이**를 비교합니다.

### 참고: 이전에 기록한 성능 측정 결과

2026-12-08에 전체 벡터 검색과 키워드 필터를 포함한 검색을 실행한 기록입니다.<br>
질문 임베딩 통신을 제외하고 각 방식은 준비 실행 10회·측정 100회로 측정했습니다.<br>
단위는 중앙값 / p95(ms)입니다.

| 방식 | 기본 정책 8개 | 더미 추가 후 1,008개 |
|---|---|---|
| ① 전체 벡터 검색 | 1.492 / 2.680 | 0.996 / 2.269 |
| ③ 키워드 필터 포함 검색 | 0.854 / 1.612 | 0.659 / 1.655 |

이 기록에서는 ③의 시간이 짧았지만, 이를 일반적인 속도 보장으로 해석하지 않습니다.<br>
두 방식은 같은 메타데이터 색인이 있는 저장소를 사용하므로, 비교하는 것은 **필터를 사용해 검색 범위를 제한했는지**입니다.<br>
색인 생성 유무만의 개선율을 측정한 결과는 아닙니다.<br>
당시 `keywords` 색인에는 1,008개 문서가 포함되어 있었고 `indexed_vectors_count`는 0이었습니다.<br>
Qdrant는 데이터 크기와 필터 조건에 따라 직접 벡터 비교 등의 검색 방법을 선택할 수 있습니다. [Qdrant의 벡터 색인·검색 방식 설명](https://qdrant.tech/documentation/manage-data/indexing/#vector-index)

> [!TIP]
> **[💡 참고] 이 수치는 모듈 분리 전 실행 기록입니다.**
>
> 기본 설정으로 수동 실행하면 질문 벡터 재사용 예상 횟수는 `2번의 데이터 크기 × 2방식 × (준비 10회 + 측정 100회) = 440회`입니다.<br>
> 이는 현재 코드의 기대값이며 위 과거 실행에서 확인한 횟수를 바꿔 적은 것이 아닙니다.<br>
> 로컬 검증에서는 더미 문서 없이 기존 서비스를 16회 실행하고, 임베딩 HTTP 요청은 질문 준비 한 건만 추가되는지 확인합니다.

[문서에서 키워드 추출하기](keyword-enrichment.md) · [10-9 기본 교재로 돌아가기](../09-keyword-metadata.md)
