package com.wuxiamate.focus.dto.request;

import java.util.UUID;

import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.NotBlank;

/** 본인 종료 회차의 이름·과목·시험·메모 수정 입력 */
public record EditTrainingRecordRequest(
		@NotBlank @TextLength(max = 100) String title, UUID subjectId, UUID examId,
		@TextLength(max = 2000) String note) {
	/**
	 * 1. 메모가 없으면 기존 값을 유지하도록 null 보존
	 * 2. 입력한 메모의 양끝 공백 제거, 빈 문자열은 저장 시 삭제
	 */
	public EditTrainingRecordRequest {
		if (note != null) {
			note = note.replaceAll("(?U)^\\s+|\\s+$", "");
		}
	}
}
