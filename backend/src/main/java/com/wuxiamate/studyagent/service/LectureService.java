package com.wuxiamate.studyagent.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;
import com.wuxiamate.studyagent.client.StudyAgentClient;
import com.wuxiamate.studyagent.client.StudyAgentClient.Video;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** 과목별 강의 후보 조회(7일 재사용)와 사용자가 이어 볼 구간 계산 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LectureService {

	private static final Duration REUSE = Duration.ofDays(7);
	private static final Duration FALLBACK = Duration.ofDays(30);
	private static final int VIDEOS_PER_CALL = 50;

	private final JdbcTemplate jdbcTemplate;
	private final AppTime appTime;
	private final StudyAgentCatalog studyAgentCatalog;
	private final StudyAgentClient studyAgentClient;

	/** 저장한 강의 한 건 (videoId가 비면 그 검색어에 맞는 영상이 없었음) */
	record Lecture(UUID id, String query, String videoId, String title, String channelTitle, int durationSeconds,
			boolean available, Instant searchedAt) {
		boolean usable() {
			return available && !videoId.isEmpty();
		}
	}

	/** 아직 보지 않은 구간(초) */
	record Range(int start, int end) {
	}

	/** 강의 하나와 아직 보지 않은 구간 (다 봤으면 빈 목록) */
	record Candidate(Lecture lecture, List<Range> remaining) {
	}

	/** 과목 하나의 강의 후보. 마지막으로 보던 강의가 맨 앞이고 나머지는 조회수순, 맞는 영상이 없으면 빈 목록 */
	record Shelf(String query, List<Candidate> candidates) {
	}

	private record Watched(UUID planId, Lecture lecture, Range range) {
	}

	// ------------------------------------------------------------
	// 1. 과목별 강의 후보
	// ------------------------------------------------------------

	/**
	 * 과목 code별 강의 후보와 남은 구간
	 * 1. 7일 안에 찾은 강의는 그대로 쓰고 나머지 과목만 Python 서버에서 검색
	 * 2. 검색에 실패하면 30일 안에 찾은 강의 사용
	 * 3. 마지막으로 보던 강의는 새 검색 결과에 없어도 맨 앞에 둠
	 * 4. 완료했거나 앞으로 예정된 계획의 구간은 본 것으로 계산, 끝내지 못한 계획의 구간은 다시 배정
	 */
	Map<String, Shelf> shelves(UUID userId, List<Subject> subjects, List<StudyProgress.Entry> entries) {
		var current = current(subjects);
		var status = entries.stream().collect(Collectors.toMap(StudyProgress.Entry::planId, StudyProgress.Entry::status));
		var watched = watched(userId).stream().filter(w -> status.containsKey(w.planId())).toList();
		var result = new HashMap<String, Shelf>();
		for (Subject subject : subjects) {
			String query = query(subject);
			var last = watched.stream().map(Watched::lecture).filter(lecture -> lecture.query().equals(query))
					.limit(1);
			var lectures = Stream.concat(last, current.getOrDefault(query, List.of()).stream())
					.filter(Lecture::usable).distinct().toList();
			result.put(subject.code(), new Shelf(query, lectures.stream()
					.map(lecture -> new Candidate(lecture, remaining(lecture, watched, status))).toList()));
		}
		return result;
	}

	/** 1. "시험명 과목 강의영상" */
	String query(Subject subject) {
		return studyAgentCatalog.knowledge(StudyMethodService.TARGET_CODE).orElseThrow().name() + " "
				+ subject.searchName() + " 강의영상";
	}

	private Map<String, List<Lecture>> current(List<Subject> subjects) {
		var saved = latest(subjects.stream().map(this::query).toList());
		Instant now = appTime.now();
		var stale = subjects.stream().filter(s -> {
			var lectures = saved.get(query(s));
			return lectures == null || lectures.getFirst().searchedAt().isBefore(now.minus(REUSE))
					|| lectures.stream().noneMatch(l -> l.usable() || l.videoId().isEmpty());
		}).toList();
		if (stale.isEmpty()) return saved;

		var exam = studyAgentCatalog.qualification(StudyMethodService.TARGET_CODE).orElseThrow();
		var names = new ArrayList<>(List.of(exam.name()));
		names.addAll(exam.aliases());
		var found = studyAgentClient.lectures(names, stale.stream()
				.map(s -> Map.of("code", s.code(), "name", s.searchName())).toList());
		var results = found.stream().collect(Collectors.toMap(StudyAgentClient.LectureResult::subject, r -> r, (a, b) -> a));
		var searched = new ArrayList<String>();
		for (Subject subject : stale) {
			String query = query(subject);
			var result = results.get(subject.code());
			if (result != null && "FOUND".equals(result.status()) && result.videos() != null) {
				result.videos().forEach(video -> save(query, video, now));
				searched.add(query);
			} else if (result != null && "NONE".equals(result.status())) {
				save(query, new Video("", "", "", 0, 0), now);
				searched.add(query);
			} else {
				saved.computeIfPresent(query,
						(key, old) -> old.getFirst().searchedAt().isBefore(now.minus(FALLBACK)) ? null : old);
			}
		}
		if (!searched.isEmpty()) saved.putAll(latest(searched));
		return saved;
	}

	/** 1. 검색어마다 가장 최근 검색에서 찾은 강의를 조회수순으로 조회 */
	private Map<String, List<Lecture>> latest(List<String> queries) {
		String marks = queries.stream().map(q -> "?").collect(Collectors.joining(","));
		return jdbcTemplate.query("""
				SELECT l.* FROM study_lectures l
				JOIN (SELECT query, MAX(searched_at) AS latest FROM study_lectures GROUP BY query) r
				  ON r.query=l.query AND r.latest=l.searched_at
				WHERE l.query IN (%s) ORDER BY l.view_count DESC, l.id
				""".formatted(marks), (rs, index) -> lecture(rs), queries.toArray()).stream()
				.collect(Collectors.groupingBy(Lecture::query, HashMap::new, Collectors.toList()));
	}

	private void save(String query, Video video, Instant now) {
		var time = StudyMethodService.utc(now);
		jdbcTemplate.update("""
				INSERT INTO study_lectures(id, query, video_id, title, channel_title, duration_seconds, view_count,
				    available, searched_at, checked_at) VALUES (?, ?, ?, ?, ?, ?, ?, TRUE, ?, ?)
				ON DUPLICATE KEY UPDATE title=VALUES(title), channel_title=VALUES(channel_title),
				    duration_seconds=VALUES(duration_seconds), view_count=VALUES(view_count), available=TRUE,
				    searched_at=VALUES(searched_at), checked_at=VALUES(checked_at)
				""", UuidV7.next().toString(), query, video.videoId(), video.title(), video.channelTitle(),
				video.durationSeconds(), video.viewCount(), time, time);
	}

	// ------------------------------------------------------------
	// 2. 이어 볼 구간
	// ------------------------------------------------------------

	/** 1. 사용자가 담은 계획의 강의 구간을 최근 계획부터 조회 */
	private List<Watched> watched(UUID userId) {
		return jdbcTemplate.query("""
				SELECT w.plan_id, w.start_seconds, w.end_seconds, l.* FROM study_plan_lectures w
				JOIN plans p ON p.id=w.plan_id JOIN study_lectures l ON l.id=w.lecture_id
				WHERE p.user_id=? AND p.deleted_at IS NULL ORDER BY p.starts_at DESC, p.id DESC
				""", (rs, index) -> new Watched(UUID.fromString(rs.getString("plan_id")), lecture(rs),
				new Range(rs.getInt("start_seconds"), rs.getInt("end_seconds"))), userId.toString());
	}

	/** 1. 전체 길이에서 본 구간을 뺀 나머지, 1분 미만으로 남은 조각은 버림 */
	private static List<Range> remaining(Lecture lecture, List<Watched> watched, Map<UUID, String> status) {
		var done = watched.stream()
				.filter(w -> w.lecture().id().equals(lecture.id()) && !"RETRY".equals(status.get(w.planId())))
				.map(Watched::range).toList();
		return subtract(lecture.durationSeconds(), done);
	}

	static List<Range> subtract(int duration, List<Range> done) {
		var rest = new ArrayList<Range>();
		int position = 0;
		for (Range range : done.stream().sorted(java.util.Comparator.comparingInt(Range::start)).toList()) {
			if (range.start() - position >= 60) rest.add(new Range(position, range.start()));
			position = Math.max(position, range.end());
		}
		if (duration - position >= 60) rest.add(new Range(position, duration));
		return rest;
	}

	// ------------------------------------------------------------
	// 3. 저장한 강의 정보 갱신
	// ------------------------------------------------------------

	/** 1. 7일 넘게 확인하지 않은 영상의 제목·길이를 갱신하고 삭제·비공개된 영상은 추천에서 제외 */
	public void refreshDetails() {
		var ids = jdbcTemplate.queryForList("""
				SELECT DISTINCT video_id FROM study_lectures
				WHERE video_id<>'' AND available AND checked_at < ? ORDER BY video_id
				""", String.class, StudyMethodService.utc(appTime.now().minus(REUSE)));
		for (int from = 0; from < ids.size(); from += VIDEOS_PER_CALL) {
			var part = ids.subList(from, Math.min(ids.size(), from + VIDEOS_PER_CALL));
			var found = studyAgentClient.videos(part);
			if (found.isEmpty()) return;
			var byId = found.get().stream().collect(Collectors.toMap(Video::videoId, v -> v, (a, b) -> a));
			var now = StudyMethodService.utc(appTime.now());
			for (String id : part) {
				var video = byId.get(id);
				if (video == null) {
					jdbcTemplate.update("UPDATE study_lectures SET available=FALSE, checked_at=? WHERE video_id=?", now, id);
				} else {
					jdbcTemplate.update("""
							UPDATE study_lectures SET title=?, channel_title=?, duration_seconds=?, view_count=?, checked_at=?
							WHERE video_id=?
							""", video.title(), video.channelTitle(), video.durationSeconds(), video.viewCount(), now, id);
				}
			}
			log.info("강의 정보 갱신 완료 (영상 {}개, 볼 수 없음 {}개)", part.size(), part.size() - byId.size());
		}
	}

	private static Lecture lecture(ResultSet rs) throws SQLException {
		return new Lecture(UUID.fromString(rs.getString("id")), rs.getString("query"), rs.getString("video_id"),
				rs.getString("title"), rs.getString("channel_title"), rs.getInt("duration_seconds"),
				rs.getBoolean("available"),
				rs.getObject("searched_at", java.time.LocalDateTime.class).toInstant(ZoneOffset.UTC));
	}
}
