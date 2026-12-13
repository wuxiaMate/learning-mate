package com.wuxiamate.quest.dto.request;

import java.time.LocalDate;

import com.wuxiamate.quest.enums.QuestPeriod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClaimRequest(@NotNull QuestPeriod periodType, @NotNull LocalDate periodStart,
		@NotBlank @Size(max = 30) String catalogVersion) {}
