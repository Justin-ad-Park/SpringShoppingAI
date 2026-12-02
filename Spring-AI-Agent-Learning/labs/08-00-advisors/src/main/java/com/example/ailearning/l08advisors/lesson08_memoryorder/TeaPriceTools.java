package com.example.ailearning.l08advisors.lesson08_memoryorder;

import org.springframework.ai.tool.annotation.Tool;

/** 08-8과 08-9에서 상품명과 가격 조회 결과를 확인하는 고정 가격 도구다. */
public class TeaPriceTools {
    @Tool(description = "상품의 가격을 원 단위로 조회합니다.")
    public int getTeaPrice(String productName) {
        return 12000;
    }
}
