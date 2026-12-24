package com.wuxiamate.studyagent.service;

import java.util.List;
import java.util.regex.Pattern;

import com.wuxiamate.studyagent.client.StudyAgentClient.GuideDraft;
import com.wuxiamate.studyagent.service.StudyBlocks.Block;

/** 계획 하나의 안내 문구(핵심 한 줄, 할 일, 완료 기준). AI 문구 검사와 기본 문구를 맡는다. */
public record StudyGuide(String focus, List<String> todo, String check) {

	private static final int GOAL_MAX = 50;
	private static final int FOCUS_MAX = 30;
	private static final int TEXT_MAX = 50;
	// 시험 용어의 숫자(제3정규형, OSI 7계층)는 두고 시간·분량·점수로 읽히는 숫자만 막는다.
	private static final Pattern FORBIDDEN = Pattern.compile("(?i)https?://|www\\.|\\]\\(|[*#`]|\\d{1,2}\\s*:\\s*\\d{2}"
			+ "|\\d+\\s*(?:분(?!할|산|류|석|기)|시간|문항|문제|점|회독|일(?!반|차)|주(?!소)|개월|%|퍼센트)"
			+ "|[일이삼사오육칠팔구]?십[일이삼사오육칠팔구]?\\s*(?:분|문항|문제)|(?:한|두|세|네|다섯)\\s*시간"
			+ "|보장|자주\\s*(?:나오|나와|나온|출제)|빈출|출제\\s*(?:예상|확률|될)|slotId|blocks");
	private static final Pattern LECTURE = Pattern.compile("강의|영상");
	private static final Pattern POLITE = Pattern.compile("요[.!]?$");

	// ------------------------------------------------------------
	// 1. AI 문구 검사
	// ------------------------------------------------------------

	/** 1. 할 일 수·글자 수·문체·금지 표현을 확인하고 어긴 이유 반환, 통과면 null */
	static String rejection(GuideDraft.Item draft, List<Block> blocks) {
		if (draft.todo() == null || draft.todo().size() != blocks.size()) return "할 일 수";
		boolean lecture = blocks.stream().anyMatch(block -> "LECTURE".equals(block.kind()));
		if (!valid(draft.focus(), FOCUS_MAX, lecture) || POLITE.matcher(draft.focus()).find()) return "핵심 한 줄";
		if (!draft.todo().stream().allMatch(text -> sentence(text, lecture))) return "할 일";
		return sentence(draft.check(), lecture) ? null : "완료 기준";
	}

	/** 1. 규칙을 지킨 주간 목표만 사용, 아니면 null */
	static String goal(String text) {
		return valid(text, GOAL_MAX, true) && POLITE.matcher(text).find() ? text : null;
	}

	private static boolean sentence(String text, boolean lecture) {
		return valid(text, TEXT_MAX, lecture) && POLITE.matcher(text).find();
	}

	private static boolean valid(String text, int max, boolean lecture) {
		return text != null && !text.isBlank() && text.codePointCount(0, text.length()) <= max
				&& !FORBIDDEN.matcher(text).find() && (lecture || !LECTURE.matcher(text).find());
	}

	// ------------------------------------------------------------
	// 2. 기본 문구
	// ------------------------------------------------------------

	/** 1. AI가 답하지 못했거나 규칙을 어긴 항목, 사용자가 과목·항목을 바꾼 계획에 쓰는 문구 */
	static StudyGuide standard(String activity, String topic, List<String> concepts, List<Block> blocks) {
		String focus = switch (activity) {
		case "REVIEW" -> "자료 없이 떠올리기";
		case "MOCK" -> "틀린 이유 나누기";
		case "RESUME" -> "지난번에 멈춘 곳";
		default -> concepts.isEmpty() ? topic : String.join(", ", concepts.subList(0, Math.min(2, concepts.size())));
		};
		String check = switch (activity) {
		case "REVIEW" -> "막힌 내용을 다시 보지 않고 적을 수 있어요";
		case "MOCK" -> "틀린 문제마다 틀린 이유가 적혀 있어요";
		default -> "‘" + topic + "’의 핵심을 자료 없이 설명할 수 있어요";
		};
		return new StudyGuide(focus, blocks.stream().map(block -> todo(block.kind(), topic)).toList(), check);
	}

	private static String todo(String kind, String topic) {
		return switch (kind) {
		case "LECTURE" -> "모르는 용어가 나오면 멈추고 한 줄로 적어요";
		case "SUMMARY" -> "‘" + topic + "’의 핵심을 보지 않고 적어요";
		case "PRACTICE" -> "‘" + topic + "’ 예제를 풀고 막힌 곳을 표시해요";
		case "RECALL" -> "‘" + topic + "’ 내용을 빈 종이에 적어요";
		case "RELEARN" -> "적지 못한 내용만 골라 다시 봐요";
		case "SOLVE" -> "답을 보지 않고 실전처럼 풀어요";
		case "GRADE" -> "채점하고 틀린 이유를 한 줄씩 적어요";
		case "CORRECT" -> "틀린 문제를 처음부터 다시 풀어요";
		default -> "지난번에 멈춘 곳부터 이어서 해요";
		};
	}
}
