package com.wuxiamate.user.dto.request;

import java.util.UUID;

import com.wuxiamate.focus.enums.SessionPlace;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record TrainingSetupRequest(
        @Min(1) @Max(180) Integer minutes,
        UUID subjectId,
        @NotNull SessionPlace place,
        @NotNull @Pattern(regexp = "NONE|RAIN|WIND") String track,
        @NotNull @Min(0) @Max(100) Integer volume,
        @NotNull @Pattern(regexp = "CYCLE|CLOCK|TARGET") String skyTime,
        @NotNull Boolean incense,
        @NotNull @Min(0) Integer version) {
}
