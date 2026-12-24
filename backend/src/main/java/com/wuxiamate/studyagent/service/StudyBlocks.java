package com.wuxiamate.studyagent.service;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 공부 칸 하나의 시간 배분. 영상은 1배속으로 계산한다. */
public final class StudyBlocks {

	/** 할 일 하나의 종류와 분 */
	public record Block(String kind, int minutes) {
		String label() {
			return switch (kind) {
			case "LECTURE" -> "강의";
			case "SUMMARY" -> "정리";
			case "PRACTICE" -> "예제";
			case "RECALL" -> "떠올리기";
			case "RELEARN" -> "다시 보기";
			case "SOLVE" -> "풀이";
			case "GRADE" -> "채점";
			case "CORRECT" -> "오답";
			default -> "이어 하기";
			};
		}
	}

	private static final int SUMMARY = 10;
	// 필기는 과목당 20문항 30분(80문항 120분), 실기는 20문항 150분의 시험 속도에 맞춘다.
	private static final int FULL_MINUTES = 180;

	private StudyBlocks() {
	}

	/** 1. 강의에 쓸 수 있는 최대 시간(분): 칸의 6분의 5 (60분이면 50분, 나머지는 정리) */
	static int lectureLimit(int minutes) {
		return minutes * 5 / 6;
	}

	/** 1. 강의 뒤 남은 시간이 25분 미만이면 모두 정리, 25분 이상이면 정리 10분과 예제 */
	static List<Block> study(int minutes, int lectureMinutes) {
		var rest = minutes - lectureMinutes;
		var blocks = rest < 25 ? List.of(new Block("SUMMARY", rest))
				: List.of(new Block("SUMMARY", SUMMARY), new Block("PRACTICE", rest - SUMMARY));
		if (lectureMinutes == 0) return blocks;
		return Stream.concat(Stream.of(new Block("LECTURE", lectureMinutes)),
				blocks.stream()).toList();
	}

	/** 1. 3분의 1은 자료 없이 떠올리고 나머지는 막힌 곳을 다시 봄 */
	static List<Block> review(int minutes) {
		int recall = Math.max(1, minutes / 3);
		return positive(new Block("RECALL", recall), new Block("RELEARN", minutes - recall));
	}

	/** 1. 풀이 → 채점 → 오답. 기준 시간보다 짧으면 같은 비율로 줄이고 길면 남는 시간을 오답에 씀 */
	static List<Block> mock(int minutes, boolean full, boolean written) {
		int solve = full ? (written ? 120 : 150) : 30;
		int grade = full ? (written ? 20 : 10) : 10;
		int standard = full ? FULL_MINUTES : 60;
		if (minutes < standard) {
			solve = Math.max(1, solve * minutes / standard);
			grade = grade * minutes / standard;
		}
		return positive(new Block("SOLVE", solve), new Block("GRADE", grade),
				new Block("CORRECT", minutes - solve - grade));
	}

	/** 1. 풀이 시간에 맞는 문항 수 (필기 1.5분, 실기 7.5분에 한 문항) */
	static int questions(List<Block> blocks, boolean written) {
		int solve = blocks.getFirst().minutes();
		return Math.max(1, written ? solve * 2 / 3 : solve * 2 / 15);
	}

	/** 1. 지난 과제의 남은 시간을 먼저 쓰고 나머지는 오답 풀이 */
	static List<Block> resume(int minutes, int resumeMinutes) {
		int resume = Math.clamp(resumeMinutes, 1, minutes);
		return positive(new Block("RESUME", resume), new Block("CORRECT", minutes - resume));
	}

	private static List<Block> positive(Block... blocks) {
		return List.of(blocks).stream().filter(block -> block.minutes() > 0).toList();
	}

	/** 1. "강의 45분 → 정리 15분" */
	static String text(List<Block> blocks) {
		return blocks.stream().map(block -> block.label() + " " + block.minutes() + "분").collect(Collectors.joining(" → "));
	}
}
