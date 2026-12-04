package com.wuxiamate.global.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * 문자열 글자 수 검사 (코드 포인트 기준)
 * - @Size와 차이: @Size는 UTF-16 단위라 이모지 1개를 2자로 계산
 * - DB char_length·프론트 Array.from(value).length와 같은 기준
 * - null은 통과 → 필수 값이면 @NotNull 함께 사용
 */
@Documented
@Constraint(validatedBy = TextLengthValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface TextLength {

    int min() default 0;

    int max() default Integer.MAX_VALUE;

    String message() default "글자 수가 범위를 벗어남";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
