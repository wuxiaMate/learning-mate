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
	private List<UUID> subjectIds = new ArrayList<>();
}
