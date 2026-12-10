package com.wuxiamate.subject.service;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.subject.dto.response.SubjectResponse;
import com.wuxiamate.subject.enums.SubjectColor;

public interface SubjectService {

	List<SubjectResponse> list(UUID userId, String query);

	SubjectResponse resolve(UUID userId, String name);

	SubjectResponse create(UUID userId, String name, SubjectColor colorKey);

	SubjectResponse update(UUID userId, UUID subjectId, String name, SubjectColor colorKey, int position);

	void delete(UUID userId, UUID subjectId);
}
