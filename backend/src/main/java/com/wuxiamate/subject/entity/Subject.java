package com.wuxiamate.subject.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.LastModifiedDate;

import com.wuxiamate.global.entity.BaseTimeEntity;
import com.wuxiamate.subject.enums.SubjectColor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자 과목
 * - 사용자별 이름, 표시 색상, 목록 정렬 순서 보관
 */
@Entity
@Table(name = "subjects")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Subject extends BaseTimeEntity {

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(nullable = false, length = 40)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(name = "color_key", nullable = false, length = 10)
	private SubjectColor colorKey;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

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
