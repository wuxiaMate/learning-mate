package com.wuxiamate.user.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 회원 직업 (users.occupation)
 * - 값 추가·삭제 시 DB 제약(ck_users_occupation)과 프론트 목록(frontend/src/lib/occupations.js)도 함께 변경
 * - label: 학습 에이전트에 전달하는 이름
 */
@Getter
@RequiredArgsConstructor
public enum Occupation {
	UNIVERSITY_STUDENT("대학생"),
	EMPLOYEE("직장인"),
	JOB_SEEKER("취준생"),
	SECONDARY_STUDENT("중·고등학생"),
	GRADUATE_STUDENT("대학원생"),
	EXAM_RETAKER("N수생"),
	CIVIL_EXAM_PREP("공시생·고시생"),
	CAREER_CHANGER("이직 준비"),
	PUBLIC_OFFICIAL("공무원·공공기관"),
	PROFESSIONAL("전문직"),
	SELF_EMPLOYED("자영업"),
	FREELANCER("프리랜서"),
	SOLDIER("군인"),
	HOMEMAKER("주부"),
	OTHER("기타");

	private final String label;
}
