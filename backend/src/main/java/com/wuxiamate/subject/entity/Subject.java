package com.wuxiamate.subject.entity;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.global.entity.BaseTimeEntity;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.subject.enums.SubjectColor;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자 과목
 * - 사용자별 이름, 표시 색상, 목록 정렬 순서 보관
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Subject extends BaseTimeEntity {

	private UUID id;

	private UUID userId;

	private String name;

	private SubjectColor colorKey;

	private int sortOrder;

	private Instant updatedAt;

	private Subject(UUID userId, String name, SubjectColor colorKey, int sortOrder, Instant now) {
		super(now);
		this.id = UuidV7.next();
		this.userId = userId;
		this.name = name;
		this.colorKey = colorKey;
		this.sortOrder = sortOrder;
		this.updatedAt = now;
	}

	public static Subject create(UUID userId, String name, SubjectColor colorKey, int sortOrder, Instant now) {
		return new Subject(userId, name, colorKey, sortOrder, now);
	}

	// ------------------------------------------------------------
	// 1. 과목 표시 정보와 순서
	// ------------------------------------------------------------

	/**
	 * 과목 표시 정보 수정
	 * 1. 이름과 색상에 검증된 요청 값 반영
	 */
	public void revise(String name, SubjectColor colorKey) {
		this.name = name;
		this.colorKey = colorKey;
	}

	/**
	 * 저장 순서 지정
	 * 1. 목록에서 계산한 0부터 시작하는 위치 반영
	 */
	public void moveTo(int sortOrder) {
		this.sortOrder = sortOrder;
	}
}
