package com.example.ailearning.l10keywords.lesson09_keywords.support;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.springframework.ai.document.Document;

/** 검색 부하 비교용 문서를 만든다. 생성한 안내 문구는 실제 업무 규칙이 아니다. */
public final class DummyPolicyDocuments {
    private static final String[] TOPICS = {
            "전시관 좌석", "사내 도서관", "화분 관리", "복도 조명", "창고 비품", "촬영 배경",
            "회의실 안내판", "보관함 표지", "휴게실 책장", "작업대 정리", "옥상 정원", "공연장 소품",
            "안내 방송", "공용 우산", "벽면 게시판", "주차장 표식", "음악실 악보", "행사장 깃발",
            "관람 동선", "실내 온도"};
    private static final String[] PLACES = {
            "동쪽 입구", "서쪽 통로", "본관 이층", "별관 지하", "중앙 홀", "북쪽 계단",
            "남쪽 창가", "안내 데스크 옆", "정문 맞은편", "휴게 공간"};
    private static final String[] ACTIONS = {
            "번호표를 세 칸 간격으로 배치합니다", "표지판의 방향을 확인합니다", "파란 상자에 기록표를 둡니다",
            "담당자 목록을 게시합니다", "여분의 자재를 정리합니다", "바닥의 표시선을 확인합니다",
            "안내 책자를 모읍니다", "점검 시간을 기록합니다", "기구를 일렬로 배치합니다", "작은 명찰을 붙입니다"};
    private static final String[] NOTES = {
            "원형 표시와 사각 표시를 번갈아 사용합니다", "임시 기호의 색은 요일에 따라 다릅니다",
            "행사 이름은 별도의 메모에 적습니다", "수량은 참고용 번호이며 금액이 아닙니다",
            "이 안내는 배경 자료를 구분하기 위한 문구입니다", "세부 위치는 현장 배치도를 따릅니다"};

    private DummyPolicyDocuments() {}

    public static List<Document> create(int count) {
        Random random = new Random(1009); // 매번 같은 문구를 생성해 비교 조건을 유지한다.
        List<Document> documents = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            String policyId = "dummy-%04d".formatted(index + 1);
            String title = "비교용 배경 정책 %04d".formatted(index + 1);
            String text = "%s\n%s에 관한 참고 안내입니다. %s에서는 %s. %s."
                    .formatted(title, TOPICS[random.nextInt(TOPICS.length)],
                            PLACES[random.nextInt(PLACES.length)], ACTIONS[random.nextInt(ACTIONS.length)],
                            NOTES[random.nextInt(NOTES.length)]);
            documents.add(Document.builder()
                    .id(UUID.nameUUIDFromBytes(policyId.getBytes(StandardCharsets.UTF_8)).toString())
                    .text(text)
                    .metadata("policy_id", policyId)
                    .metadata("title", title)
                    // 더미마다 채팅 모델을 호출하지 않는다. 임베딩만 실제 모델로 만든다.
                    .metadata("excerpt_keywords", "배경, 참고")
                    .metadata("keywords", List.of("배경", "참고"))
                    .build());
        }
        return documents;
    }
}
