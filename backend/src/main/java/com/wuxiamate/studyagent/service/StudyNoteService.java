package com.wuxiamate.studyagent.service;

import java.io.IOException;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog.Subject;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 정보처리기사 비법 노트. 형식·합격 기준은 시험 지식에서, 공부법·책·강의는 후기를 읽고 정리한 파일에서 가져온다. */
@Service
public class StudyNoteService {

	private static final String TARGET_CODE = StudyMethodService.TARGET_CODE;

	/** content는 화면이 그대로 그리는 공부법·주의할 점·책·강의·출처 */
	public record Note(String format, String passRule, List<String> subjects, JsonNode content) {
	}

	private final List<Note> notes;

	/** 1. 시작할 때 파일을 읽고, 필기·실기 가운데 하나라도 없으면 시작 중단 */
	public StudyNoteService(StudyAgentCatalog catalog, JsonMapper mapper) throws IOException {
		var contents = mapper.readTree(
				new ClassPathResource("studyagent/notes/" + TARGET_CODE + ".json").getContentAsByteArray());
		notes = catalog.edition(TARGET_CODE, null).orElseThrow().stages().stream().map(stage -> {
			var content = contents.get(stage.code());
			Assert.notNull(content, "비법 노트가 없는 시험 단계: " + stage.code());
			return new Note(stage.format(), stage.passRule(), stage.subjects().stream().map(Subject::name).toList(),
					content);
		}).toList();
	}

	/** 1. 필기(1)·실기(2)의 비법 노트, 그 밖의 단계는 VALIDATION_FAILED */
	public Note find(int stage) {
		if (stage < 1 || stage > notes.size()) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		return notes.get(stage - 1);
	}
}
