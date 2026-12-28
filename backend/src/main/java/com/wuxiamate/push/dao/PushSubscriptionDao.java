package com.wuxiamate.push.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.push.dto.PushSubscription;

/** 알림을 받을 기기의 조회와 변경 */
@Mapper
public interface PushSubscriptionDao {

	/** 1. 사용자가 알림을 켠 기기 조회 */
	List<PushSubscription> findByUserId(@Param("userId") UUID userId);

	/** 1. 사용자가 이미 켠 기기인지 확인 */
	boolean existsOwned(@Param("userId") UUID userId, @Param("endpoint") String endpoint);

	/** 1. 새 기기 저장, 이미 있는 주소면 소유자와 키 교체 */
	void upsert(@Param("userId") UUID userId, @Param("subscription") PushSubscription subscription,
			@Param("now") Instant now);

	/** 1. 최근에 켠 기기만 남기고 오래된 기기 제거 */
	void deleteOldest(@Param("userId") UUID userId, @Param("keep") int keep);

	/** 1. 소유한 기기 제거 */
	void deleteOwned(@Param("userId") UUID userId, @Param("endpoint") String endpoint);

	/** 1. 더는 쓸 수 없는 주소 제거 */
	void deleteByEndpoint(@Param("endpoint") String endpoint);
}
