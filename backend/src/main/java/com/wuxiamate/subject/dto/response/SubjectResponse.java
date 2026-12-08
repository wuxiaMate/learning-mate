package com.wuxiamate.subject.dto.response;

import java.util.UUID;

import com.wuxiamate.subject.entity.Subject;
import com.wuxiamate.subject.enums.SubjectColor;

/** 과목 목록과 편집에 필요한 식별자, 이름, 색상, 정렬 순서 */
public record SubjectResponse(UUID id, String name, SubjectColor colorKey, int sortOrder) {

	/**
	 * 목록·편집 공통 응답 생성
	 * 1. 과목의 식별자와 표시 정보로 응답 생성
	 */
	public static SubjectResponse from(Subject subject) {
		return new SubjectResponse(subject.getId(), subject.getName(), subject.getColorKey(), subject.getSortOrder());
	}
}
