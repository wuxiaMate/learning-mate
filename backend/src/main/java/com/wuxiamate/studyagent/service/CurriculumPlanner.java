package com.wuxiamate.studyagent.service;

import static com.wuxiamate.studyagent.service.StudyRoadmap.MOCK;
import static com.wuxiamate.studyagent.service.StudyRoadmap.RESUME;
import static com.wuxiamate.studyagent.service.StudyRoadmap.REVIEW;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.wuxiamate.global.validation.InputLimits;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;
import com.wuxiamate.studyagent.dto.CurriculumResponse.Item;
import com.wuxiamate.studyagent.dto.CurriculumResponse.LecturePart;
import com.wuxiamate.studyagent.dto.CurriculumResponse.Reference;
import com.wuxiamate.studyagent.service.LectureService.Candidate;
import com.wuxiamate.studyagent.service.LectureService.Lecture;
import com.wuxiamate.studyagent.service.LectureService.Range;
import com.wuxiamate.studyagent.service.LectureService.Shelf;
import com.wuxiamate.studyagent.service.StudyBlocks.Block;
import com.wuxiamate.studyagent.service.StudyRoadmap.Unit;

/**
 * 할 일이 정해진 공부 칸에 강의 구간과 시간 배분을 붙인다. AI를 쓰지 않는다.
 * 처음 만들 때와 사용자가 수정했을 때, 저장할 때 같은 규칙을 쓴다.
 */
final class CurriculumPlanner {

	/** 배치할 공부 칸 하나 (lecture: 강의를 넣을지) */
	record Task(String slotId, LocalDate date, LocalTime start, int minutes, Unit unit, String activity, String reason,
			int resumeMinutes, String previousTitle, boolean lecture) {
	}

	/** 이번 배치에서 줄어드는 강의의 남은 구간 */
	private record Progress(Lecture lecture, Deque<Range> remaining) {
		boolean started() {
			return !remaining.isEmpty() && !remaining.peek().equals(new Range(0, lecture.durationSeconds()));
		}
	}

	// 새 강의는 공부 시간의 40% 이상을 채울 수 있는 영상부터 고른다.
	private static final double LECTURE_SHARE = 0.4;

	private final List<Subject> subjects;
	private final boolean mock;
	private final boolean written;
	private final Map<String, Shelf> shelves;

	CurriculumPlanner(List<Subject> subjects, String mode, boolean written, Map<String, Shelf> shelves) {
		this.subjects = subjects;
		this.mock = "모의고사".equals(mode);
		this.written = written;
		this.shelves = shelves;
	}

	/**
	 * 강의와 시간 배치
	 * 1. 날짜·시각 순으로 같은 과목의 강의를 이어서 배정
	 * 2. 칸마다 시간 배분, 제목, 기본 안내 문구를 만들고 시간 순으로 반환
	 */
	List<Item> plan(List<Task> tasks) {
		var progress = new HashMap<String, List<Progress>>();
		shelves.forEach((code, shelf) -> progress.put(code, shelf.candidates().stream()
				.map(c -> new Progress(c.lecture(), new ArrayDeque<>(c.remaining()))).toList()));
		var week = new LinkedHashMap<String, Set<Reference>>();
		var items = new ArrayList<Item>();
		for (Task task : tasks.stream().sorted(Comparator.comparing(Task::date).thenComparing(Task::start)).toList()) {
			Shelf shelf = shelves.get(task.unit().subject());
			String activity = task.activity();
			LecturePart part = null;
			List<Block> blocks;
			if (REVIEW.equals(activity)) {
				blocks = StudyBlocks.review(task.minutes());
			} else if (mock) {
				blocks = RESUME.equals(activity) ? StudyBlocks.resume(task.minutes(), task.resumeMinutes())
						: StudyBlocks.mock(task.minutes(), "full".equals(task.unit().key()), written);
			} else {
				if (task.lecture() && shelf != null) part = next(progress.get(task.unit().subject()), task.minutes());
				blocks = StudyBlocks.study(task.minutes(), part == null ? 0 : minutes(part));
				if (!RESUME.equals(activity)) activity = part == null ? "PRACTICE" : "LECTURE";
			}
			if (part != null) {
				week.computeIfAbsent(task.unit().subject(), code -> new LinkedHashSet<>()).add(new Reference(part.title(),
						part.url().replaceFirst("&t=.*", ""), length(part.durationSeconds())));
			}
			var references = new ArrayList<Reference>();
			if (shelf != null && shelf.candidates().isEmpty()) {
				references.add(search(shelf.query()));
			} else if (shelf != null && REVIEW.equals(activity)) {
				references.addAll(week.getOrDefault(task.unit().subject(),
						Set.of(reference(shelf.candidates().getFirst().lecture()))));
			} else if (shelf != null && mock) {
				references.add(reference(fitting(shelf, task.minutes())));
			} else if (REVIEW.equals(activity)) {
				week.values().forEach(references::addAll);
			}
			items.add(item(task, activity, blocks, part, references));
		}
		return items;
	}

	private Item item(Task task, String activity, List<Block> blocks, LecturePart part, List<Reference> references) {
		String topic = topic(task.unit());
		var guide = StudyGuide.standard(activity, topic, concepts(task.unit()), blocks);
		int weekday = task.date().getDayOfWeek().getValue() - 1;
		return new Item(task.slotId(), task.date(), weekday, task.start().toString(),
				task.start().plusMinutes(task.minutes()).toString(), task.minutes(), mock ? "모의" : "개념",
				RuleBasedCurriculum.truncate(title(task, blocks), InputLimits.PLAN_TITLE_MAX), StudyBlocks.text(blocks),
				task.unit().key(), task.unit().subject(), activity, task.reason(), task.resumeMinutes(), blocks, part,
				references, guide.focus(), guide.todo(), guide.check());
	}

	private String title(Task task, List<Block> blocks) {
		if (RESUME.equals(task.activity()) && task.previousTitle() != null) {
			return "이어서 · " + task.previousTitle().replaceFirst("^이어서 · ", "");
		}
		String scope = plain(task.unit().scope());
		if (REVIEW.equals(task.activity())) return "review".equals(task.unit().key()) ? scope : scope + " 복습";
		if (MOCK.equals(task.activity())) return scope + " 모의고사 " + StudyBlocks.questions(blocks, written) + "문항";
		return scope;
	}

	// ------------------------------------------------------------
	// 1. 강의 구간
	// ------------------------------------------------------------

	/**
	 * 이번에 볼 강의 구간
	 * 1. 보던 강의가 있으면 이어서 봄
	 * 2. 없으면 조회수순으로 공부 시간의 40% 이상을 채우는 첫 강의, 그런 강의가 없으면 가장 많이 채우는 강의
	 * 3. 남은 강의가 없으면 null
	 */
	private static LecturePart next(List<Progress> lectures, int minutes) {
		int limit = StudyBlocks.lectureLimit(minutes) * 60;
		var left = lectures.stream().filter(progress -> !progress.remaining().isEmpty()).toList();
		if (left.isEmpty() || limit == 0) return null;
		var chosen = left.stream().filter(Progress::started).findFirst()
				.or(() -> left.stream().filter(p -> share(p.remaining().peek(), limit) >= minutes * 60 * LECTURE_SHARE)
						.findFirst())
				.orElseGet(() -> left.stream().max(Comparator.comparingInt(p -> share(p.remaining().peek(), limit)))
						.orElseThrow());
		var range = chosen.remaining().pop();
		int end = Math.min(range.end(), range.start() + share(range, limit));
		// 1분도 안 되는 끝부분은 다음 계획으로 넘기지 않고 함께 본다.
		if (range.end() - end < 60) end = range.end();
		else chosen.remaining().push(new Range(end, range.end()));
		var lecture = chosen.lecture();
		return new LecturePart(lecture.id(), lecture.title(), lecture.channelTitle(),
				watchUrl(lecture.videoId(), range.start()), lecture.durationSeconds(), range.start(), end);
	}

	/** 1. 자투리가 남지 않게 남은 길이를 필요한 횟수로 고르게 나눈 한 번 분량(초, 분 단위 올림) */
	private static int share(Range range, int limit) {
		int length = range.end() - range.start();
		int times = Math.ceilDiv(length, limit);
		return Math.ceilDiv(Math.ceilDiv(length, times), 60) * 60;
	}

	/** 1. 모의고사에서 참고할 강의: 공부 시간 안에 볼 수 있는 첫 강의, 없으면 가장 짧은 강의 */
	private static Lecture fitting(Shelf shelf, int minutes) {
		var lectures = shelf.candidates().stream().map(Candidate::lecture).toList();
		return lectures.stream().filter(lecture -> lecture.durationSeconds() <= minutes * 60).findFirst()
				.orElseGet(() -> lectures.stream().min(Comparator.comparingInt(Lecture::durationSeconds)).orElseThrow());
	}

	private static Reference reference(Lecture lecture) {
		return new Reference(lecture.title(), watchUrl(lecture.videoId(), 0), length(lecture.durationSeconds()));
	}

	private static int length(int seconds) {
		return Math.max(1, Math.round(seconds / 60f));
	}

	private static int minutes(LecturePart part) {
		return length(part.endSeconds() - part.startSeconds());
	}

	static String watchUrl(String videoId, int start) {
		return "https://www.youtube.com/watch?v=" + videoId + (start > 0 ? "&t=" + start + "s" : "");
	}

	private static Reference search(String query) {
		return new Reference("유튜브에서 ‘" + query + "’ 찾기",
				"https://www.youtube.com/results?search_query=" + URLEncoder.encode(query, StandardCharsets.UTF_8),
				null);
	}

	// ------------------------------------------------------------
	// 2. 항목 이름과 개념
	// ------------------------------------------------------------

	/** 1. 괄호 설명을 뺀 이름 */
	static String plain(String scope) {
		return scope.replaceAll("\\([^)]*\\)", "").strip();
	}

	/** 1. 과목을 뺀 항목 이름, 모의고사는 과목 이름 */
	static String topic(Unit unit) {
		String scope = plain(unit.scope());
		int index = scope.indexOf(" · ");
		return index < 0 ? scope : scope.substring(index + 3);
	}

	/** 1. 항목의 대표 개념, 과목별 모의고사는 과목의 항목, 전 범위는 과목 이름 */
	List<String> concepts(Unit unit) {
		if ("full".equals(unit.key())) return subjects.stream().map(Subject::name).toList();
		var subject = subjects.stream().filter(s -> s.code().equals(unit.subject())).findFirst().orElse(null);
		if (subject == null) return List.of();
		if (mock) return subject.topics().stream().map(CurriculumPlanner::plain).toList();
		int index = Integer.parseInt(unit.key().substring(unit.key().indexOf('-') + 1));
		return subject.concepts().get(subject.topics().get(index));
	}
}
