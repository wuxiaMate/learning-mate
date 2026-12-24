package com.wuxiamate.global.validation;

import org.springframework.boot.jackson.JacksonComponent;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.jdk.StringDeserializer;

/**
 * JSON 요청 본문의 모든 문자열 앞뒤 공백 제거
 * - @JacksonComponent: Spring이 Jackson에 자동 등록, 모든 String 필드에 적용
 * - 기본 String 변환 후 strip()만 추가 (null은 그대로)
 * - 공백만 있는 값은 ""가 됨 → 길이·필수 검증에서 걸러짐
 * - 대상 아님: 쿼리 파라미터·경로 변수 (JSON 본문만 해당)
 */
@JacksonComponent
public class StripStringDeserializer extends StringDeserializer {

    @Override
    public String deserialize(JsonParser parser, DeserializationContext context) {
        String value = super.deserialize(parser, context);
        return value == null ? null : value.strip();
    }
}
