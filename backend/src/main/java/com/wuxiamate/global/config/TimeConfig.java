package com.wuxiamate.global.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 시간 관련 빈 등록
 * - Clock: 현재 시각 출처, 테스트에서 고정 시계로 교체 가능
 * - ZoneId: 서비스 시간대(app.zone), 서버 OS 시간대와 무관
 */
@Configuration
public class TimeConfig {

	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	public ZoneId appZone(@Value("${app.zone}") String zone) {
		return ZoneId.of(zone);
	}
}
