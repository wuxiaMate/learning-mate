package com.wuxiamate.growth.dto.request;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.growth.enums.Realm;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 수련 결과값과 판정 전 성장 상태를 가정한 미리보기 입력 */
public record SessionRewardPreviewRequest(
		@Schema(example = "SECLUSION") @NotNull SessionKind kind,
		@Schema(example = "3120") @NotNull @PositiveOrZero Integer focusSeconds,
		@Schema(description = "폐관 수련 목표 시간(초). 운기 조식은 생략", example = "3000")
		@Min(60) @Max(10_800) Integer targetSeconds,
		@Schema(description = "집중률(%). 폐관 순공 1분 이상이면 필수", example = "82")
		@Min(0) @Max(100) Integer focusRate,
		@Schema(example = "950") @NotNull @PositiveOrZero Long currentInnerPower,
		@Schema(example = "SAMRYU") @NotNull Realm currentRealm
) {
}
