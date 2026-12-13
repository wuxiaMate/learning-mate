package com.wuxiamate.quest.dto.response;

import java.time.Instant;

import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.service.GrowthService.Summary;

public record ClaimResult(boolean granted, int reward, Instant claimedAt, Realm promotion, Summary growth) {}
