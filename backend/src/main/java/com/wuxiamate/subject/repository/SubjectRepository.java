package com.wuxiamate.subject.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wuxiamate.subject.entity.Subject;

/** subjects 테이블 접근 */
public interface SubjectRepository extends JpaRepository<Subject, UUID> {

	// ------------------------------------------------------------
	// 1. 과목 조회
	// ------------------------------------------------------------

	/**
	 * 내 과목 목록 조회
	 * 1. 사용자 ID로 범위 제한
	 * 2. 정렬 순서 오름차순, 같은 순서는 ID 오름차순 반환
	 */
	List<Subject> findAllByUserIdOrderBySortOrderAscIdAsc(UUID userId);

	/**
	 * 사용자별 이름 조회
	 * 1. 현재 사용자와 대소문자를 포함한 동일 이름으로 조회
	 */
	Optional<Subject> findByUserIdAndName(UUID userId, String name);

	/**
	 * 사용자별 과목 조회
	 * 1. 과목 ID와 사용자 ID가 모두 일치하는 행 조회 (없으면 빈 Optional)
	 */
	Optional<Subject> findByIdAndUserId(UUID subjectId, UUID userId);

	/**
	 * 생성 가능 개수 확인
	 * 1. 사용자 기준 과목 개수 조회
	 */
	long countByUserId(UUID userId);

	/**
	 * 새 과목이 들어갈 정렬 순서 계산
	 * 1. 현재 마지막 정렬 순서의 다음 값 반환 (빈 목록 0)
	 */
	@Query("select coalesce(max(s.sortOrder), -1) + 1 from Subject s where s.userId = :userId")
	int nextSortOrder(@Param("userId") UUID userId);

	// ------------------------------------------------------------
	// 2. 과목 추가 및 계정 정리
	// ------------------------------------------------------------

	/**
	 * 동일한 이름이 없는 경우 과목 추가
	 * 1. 사용자별 이름 제약을 기준으로 INSERT
	 * 2. 이름 충돌 시 기존 행을 유지하고 0 반환
	 */
	@Modifying
	@Query(value = """
			INSERT INTO subjects (user_id, name, color_key, sort_order)
			VALUES (:userId, :name, :colorKey, :sortOrder)
			ON CONFLICT (user_id, name) DO NOTHING
			""", nativeQuery = true)
	int insertIfMissing(@Param("userId") UUID userId, @Param("name") String name,
			@Param("colorKey") String colorKey, @Param("sortOrder") int sortOrder);

	/**
	 * 계정 영구 삭제 전 과목 정리
	 * 1. 해당 사용자의 과목 일괄 삭제
	 */
	@Modifying
	@Query("delete from Subject s where s.userId = :userId")
	void deleteAllOfUser(@Param("userId") UUID userId);
}
