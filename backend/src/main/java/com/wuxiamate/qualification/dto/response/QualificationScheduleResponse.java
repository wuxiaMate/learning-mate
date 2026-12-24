package com.wuxiamate.qualification.dto.response;

import java.time.LocalDate;

import com.wuxiamate.studyagent.service.InformationExamSchedule.Period;

/** 국가자격 한 회차의 필기·실기 일정. 일정이 없는 단계는 null */
public record QualificationScheduleResponse(
		String id, String qualificationName, String round, Stage written, Stage practical) {

	/** 한 단계의 원서 접수, 시험, 합격 발표 날짜. 접수·발표일은 없으면 null */
	public record Stage(LocalDate registerStart, LocalDate registerEnd,
			LocalDate examStart, LocalDate examEnd, LocalDate passDate) {

		/** 1. 큐넷 일정이 없으면 null, 있으면 화면용 단계 일정으로 변환 */
		public static Stage from(Period period) {
			return period == null ? null : new Stage(period.registerStart(), period.registerEnd(),
					period.start(), period.end(), period.passDate());
		}
	}
}
