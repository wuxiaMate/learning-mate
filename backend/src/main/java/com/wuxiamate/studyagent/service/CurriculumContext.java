package com.wuxiamate.studyagent.service;

import java.util.List;

import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.KnowledgeStage;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Link;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Profile;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;
import com.wuxiamate.studyagent.dto.CurriculumResponse.ExamRef;
import com.wuxiamate.studyagent.dto.CurriculumResponse.Item;
import com.wuxiamate.studyagent.service.CurriculumSlots.Slot;

/**
 * 커리큘럼 한 건을 짜는 데 쓰는 재료 (Spring이 결정적으로 고른 값)
 * - roadmap·items: 서버가 확정한 진도와 계획 (정보처리기사만, 그 밖은 null)
 * - knowledgeStage: 사람이 정리한 시험 지식의 단계 (grounded일 때만)
 * - basis: 근거로 쓴 출제기준 판 이름 (grounded일 때만)
 * - job: 회원 정보의 직업 이름 (아직 입력하지 않은 회원은 null)
 * - method: 미리 조사한 공부법 (정보처리기사만, 아직 없으면 null)
 * - guideRules: 안내 문구에 참고할 공부 방법 (직업 묶음의 조언 우선)
 * - referenceSubjects: 공공데이터 과목명 (근거가 아닌 참고, grounded가 아닐 때만)
 */
public record CurriculumContext(String field, String fieldLabel, String targetName, String stageLabel, String studyMode,
		boolean grounded, String basis, KnowledgeStage knowledgeStage, List<String> referenceSubjects, Profile profile,
		String phase, Integer daysLeft, ExamRef exam, String job, String request, List<Slot> slots,
		List<Link> officialLinks, StudyRoadmap roadmap, List<Item> items, StudyMethod method, List<String> guideRules) {

	/** 1. 화면·제목에 쓰는 시험 이름 (단계가 있으면 "이름 단계") */
	public String display() {
		return stageLabel == null || stageLabel.isBlank() ? targetName : targetName + " " + stageLabel;
	}

	/** 1. 시험 지식의 과목 목록, 근거가 없으면 빈 목록 */
	public List<Subject> subjects() {
		return knowledgeStage == null ? List.of() : knowledgeStage.subjects();
	}
}
