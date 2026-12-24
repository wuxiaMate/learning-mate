package com.wuxiamate.exam.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 시험 정보와 과목 연결을 담는 MyBatis 조회·저장 모델 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Exam {

	private UUID id;
	private String name;
	private LocalDate examDate;
	// 학습 에이전트에서 추가한 시험인지 (아니면 과목 관리에서 추가한 시험)
	private boolean studyAgent;
	private List<UUID> subjectIds = new ArrayList<>();
}
