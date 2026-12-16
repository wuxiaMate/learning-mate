package com.wuxiamate.quest.dto.request;

import java.time.LocalDate;

import com.wuxiamate.quest.enums.QuestPeriod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 사용자가 확인한 목록의 기간과 버전 */
public record ClaimRequest(@NotNull QuestPeriod periodType, @NotNull LocalDate periodStart,
		@NotBlank @Size(max = 30) String catalogVersion) {}
