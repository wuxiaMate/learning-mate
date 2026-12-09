package com.wuxiamate.user.service;

import java.util.UUID;

import com.wuxiamate.user.dto.response.MarketingConsentResponse;

public interface MarketingConsentService {

	MarketingConsentResponse getConsent(UUID userId);

	MarketingConsentResponse saveConsent(UUID userId, boolean agreed, String version);
}
