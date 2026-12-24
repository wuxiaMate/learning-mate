package com.wuxiamate.studyagent.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;
import com.wuxiamate.studyagent.service.CurriculumSlots.Slot;
import com.wuxiamate.studyagent.service.StudyBlocks.Block;
import com.wuxiamate.studyagent.service.StudyGuide;
import com.wuxiamate.studyagent.service.StudyRoadmap;

/**
 * 1주일 커리큘럼 생성 결과
 * - source: LLM(에이전트) 또는 RULE(규칙 기반 대체)
 * - grounded: 사람이 정리한 시험 지식으로 짰는지
 * - basis: 근거로 쓴 출제기준 판 (예: 출제기준 2027.1.1~2029.12.31)
 * - phase: 시험일까지 남은 기간 단계 (base·focus·final)
 * - exam: 단계 계산에 쓴 내 시험 (없으면 null)
 * - subjects: 계획을 고칠 때 고를 과목과 항목 (정보처리기사만, 그 밖은 null)
 */
public record CurriculumResponse(String source, boolean grounded, String basis, String phase, Integer daysLeft, ExamRef exam,
		String weekGoal, Diagnosis diagnosis, List<Item> items, List<Material> materials, String notice,
		int remaining, StudyRoadmap roadmap, List<Subject> subjects) {

	/** 내 시험 요약 */
	public record ExamRef(UUID id, String name, LocalDate date) {
	}

	/** 자유 서술에서 뽑은 응시 횟수·약한 과목 이름·메모 */
	public record Diagnosis(int attempts, List<String> weakSubjects, String note) {
	}

	/**
	 * 구간 하나 = 계획 하나 (weekday 0=월)
	 * - slotId: 고치거나 빼도 바뀌지 않는 계획의 ID
	 * - unitKey 이하: 정보처리기사만 있음 (그 밖은 null)
	 * - activity: LECTURE·PRACTICE·REVIEW·MOCK·RESUME
	 * - lecture: 이번에 볼 강의 구간 (없으면 null), references: 시간을 따로 두지 않는 다시 보기·검색 링크
	 * - focus·todo·check: 핵심 한 줄, blocks 순서의 할 일, 완료 기준
	 */
	public record Item(String slotId, LocalDate date, int weekday, String time, String end, int minutes, String tag,
			String title, String detail, String unitKey, String subject, String activity, String reason,
			int resumeMinutes, List<Block> blocks, LecturePart lecture, List<Reference> references, String focus,
			List<String> todo, String check) {

		/** 1. 시간 배분과 강의가 없는 일반 시험의 계획 */
		public static Item simple(Slot slot, String tag, String title, String detail) {
			return new Item(slot.slotId(), slot.date(), slot.weekday(), slot.time(), slot.end(), slot.minutes(), tag, title,
					detail, null, null, null, null, 0, null, null, List.of(), null, null, null);
		}

		/** 1. 안내 문구만 바꾼 계획 */
		public Item withGuide(StudyGuide guide) {
			return new Item(slotId, date, weekday, time, end, minutes, tag, title, detail, unitKey, subject, activity, reason,
					resumeMinutes, blocks, lecture, references, guide.focus(), guide.todo(), guide.check());
		}
	}

	/** 유튜브 강의와 이번에 볼 구간(초) */
	public record LecturePart(UUID id, String title, String channelTitle, String url, int durationSeconds,
			int startSeconds, int endSeconds) {
	}

	/** 함께 보여 줄 링크 (minutes: 영상 길이, 검색 링크는 null) */
	public record Reference(String title, String url, Integer minutes) {
	}

	/** 학습자료 (kind: 공식·참고·유튜브·수련) */
	public record Material(String kind, String title, String url) {
	}
}
