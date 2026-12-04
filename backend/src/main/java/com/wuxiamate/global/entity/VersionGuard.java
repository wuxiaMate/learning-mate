package com.wuxiamate.global.entity;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

/**
 * 수정 요청의 version과 DB 행 version 비교
 *
 * <p>@Version만으로 부족한 이유
 * - @Version은 같은 순간 겹친 두 트랜잭션만 감지
 * - 두 탭 시나리오: 탭 A·B가 version 3을 조회 → A 저장(4) → B 저장
 *   B 요청 처리 시 DB에서 version 4를 새로 읽으므로 @Version은 충돌로 보지 않음 → A의 수정을 덮어씀
 * - 해결: 조회 응답에 version을 내려주고, 수정 요청에 그 값을 받아 여기서 비교
 *
 * <p>사용 순서 (version 컬럼이 있는 테이블의 수정 API)
 * 1. 엔티티에 @Version 필드 추가
 * 2. 조회 응답 DTO에 version 포함
 * 3. 수정 요청 DTO에 version 포함
 * 4. 서비스에서 엔티티 조회 직후 VersionGuard.check(entity.getVersion(), request.version())
 * 5. 이후 겹친 트랜잭션은 @Version이 감지 → 둘 다 409 CONCURRENT_MODIFICATION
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
