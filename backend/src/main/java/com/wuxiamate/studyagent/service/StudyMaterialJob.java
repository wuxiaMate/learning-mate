package com.wuxiamate.studyagent.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** 공부법을 주 1회 미리 조사하고 저장한 강의 정보를 최신으로 맞춘다. */
@Component
@RequiredArgsConstructor
public class StudyMaterialJob {

	private final StudyMethodService studyMethodService;
	private final LectureService lectureService;

	/** 1. 6시간마다 확인하되 갱신 시기가 된 것만 처리 (서버를 다시 켜도 중복 조사하지 않음) */
	@Scheduled(initialDelayString = "${app.study-agent.material-initial-delay:PT1M}",
			fixedDelayString = "${app.study-agent.material-delay:PT6H}")
	@SchedulerLock(name = "study-agent-materials", lockAtMostFor = "PT30M")
	public void run() {
		LockAssert.assertLocked();
		lectureService.refreshDetails();
		studyMethodService.refresh();
	}
}
