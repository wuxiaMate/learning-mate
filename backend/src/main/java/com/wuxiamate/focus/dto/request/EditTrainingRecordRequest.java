package com.wuxiamate.focus.dto.request;

import java.util.UUID;

import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.NotBlank;

public record EditTrainingRecordRequest(
		@NotBlank @TextLength(max = 100) String title, UUID subjectId, UUID examId) {
}
