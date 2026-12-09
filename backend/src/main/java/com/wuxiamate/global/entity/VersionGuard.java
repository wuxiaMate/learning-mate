package com.wuxiamate.global.entity;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

/**
 * 수정 요청의 version과 DB 행 version 비교
 *
 * <p>갱신 시 버전 조건만으로 부족한 이유
 * - UPDATE의 버전 조건은 같은 버전을 읽고 겹친 두 트랜잭션을 감지
 * - 두 탭 시나리오: 탭 A·B가 version 3을 조회 → A 저장(4) → B 저장
 *   B 요청이 DB에서 version 4를 새로 읽고 그대로 갱신하면 A의 수정을 덮어씀
 * - 해결: 조회 응답에 version을 내려주고, 수정 요청에 그 값을 받아 여기서 비교
 *
 * <p>사용 순서 (version 컬럼이 있는 테이블의 수정 API)
 * 1. 엔티티에 version 필드 추가
 * 2. 조회 응답 DTO에 version 포함
 * 3. 수정 요청 DTO에 version 포함
 * 4. 서비스에서 엔티티 조회 직후 VersionGuard.check(entity.getVersion(), request.version())
 * 5. UPDATE에서 기존 version을 조건으로 사용하고 version을 증가
 * 6. 갱신 행이 0개이면 409 CONCURRENT_MODIFICATION
 */
public final class VersionGuard {

    private VersionGuard() {
    }

    // 다르면 409 CONCURRENT_MODIFICATION
    public static void check(long currentVersion, long requestVersion) {
        if (currentVersion != requestVersion) {
            throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
        }
    }
}
