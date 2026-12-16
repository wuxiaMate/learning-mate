package com.wuxiamate.quest.dto.response;

import java.time.Instant;

import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.service.GrowthService.Summary;

/** 최초 지급 여부와 금액·시각·승급 및 최신 성장 결과 */
public record ClaimResult(boolean granted, int reward, Instant claimedAt, Realm promotion, Summary growth) {}
