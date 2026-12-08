package com.wuxiamate.user.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.terms.TermsCatalog;
import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.terms.TermsType;
import com.wuxiamate.user.dto.response.MarketingConsentResponse;
import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.entity.UserTermsAgreement;
import com.wuxiamate.user.repository.UserRepository;
import com.wuxiamate.user.repository.UserTermsAgreementRepository;

import lombok.RequiredArgsConstructor;

/**
 * 로그인 사용자의 마케팅 수신 상태와 변경 이력 관리
 * - 마케팅의 최신 약관 결정으로 현재 수신 여부 판단
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MarketingConsentService {

	private final UserRepository userRepository;
	private final UserTermsAgreementRepository agreementRepository;
	private final TermsCatalog termsCatalog;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 마케팅 수신 동의 조회 및 변경
	// ------------------------------------------------------------

	/**
	 * 현재 마케팅 수신 동의 조회
	 * 1. 사용자 ID로 최신 마케팅 결정 조회 (이력이 없으면 수신 미동의)
	 * 2. 수신 동의 상태와 현재 시행 약관 버전·안내 문구 반환
	 */
	public MarketingConsentResponse getConsent(UUID userId) {
		boolean agreed = latestConsent(userId).map(UserTermsAgreement::isAgreed).orElse(false);
		return response(agreed, marketingTerms());
	}

	/**
	 * 마케팅 수신 동의 또는 철회 저장
	 * 1. 화면의 약관 버전 검증 (시행 버전과 다르면 409 TERMS_VERSION_OUTDATED)
	 * 2. 사용자 행 잠금 획득 (대상이 없으면 404 USER_NOT_FOUND)
	 * 3. 최신 이력과 동의 여부·버전을 비교해 달라진 경우에만 새 결정 추가
	 * 4. 현재 수신 상태와 시행 약관 정보 반환
	 */
	@Transactional
	public MarketingConsentResponse saveConsent(UUID userId, boolean agreed, String version) {
		TermsCatalog.Item terms = marketingTerms();
		if (!terms.version().equals(version)) {
			throw new BusinessException(ErrorCode.TERMS_VERSION_OUTDATED);
		}

		User user = userRepository.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
		boolean duplicate = latestConsent(userId)
				.filter(last -> last.isAgreed() == agreed && last.getTermsVersion().equals(version))
				.isPresent();
		if (!duplicate) {
			TermsDecision decision = new TermsDecision(TermsType.MARKETING, version, agreed, appTime.now());
			agreementRepository.save(UserTermsAgreement.record(user, decision));
		}
		return response(agreed, terms);
	}

	/**
	 * 사용자별 최신 마케팅 결정 조회
	 * 1. 사용자 ID와 마케팅 종류로 최근 결정 한 건 조회
	 */
	private Optional<UserTermsAgreement> latestConsent(UUID userId) {
		return agreementRepository.findFirstByUserIdAndTermsTypeOrderByDecidedAtDescIdDesc(userId, TermsType.MARKETING);
	}

	/**
	 * 현재 시행 중인 마케팅 약관 조회
	 * 1. 약관 목록에서 마케팅 항목 선택 (항목 누락 시 NoSuchElementException)
	 */
	private TermsCatalog.Item marketingTerms() {
		return termsCatalog.items().stream()
				.filter(item -> item.type() == TermsType.MARKETING)
				.findFirst()
				.orElseThrow();
	}

	/**
	 * 마케팅 설정 응답 생성
	 * 1. 동의 여부와 시행 약관의 버전·안내 문구 결합
	 */
	private MarketingConsentResponse response(boolean agreed, TermsCatalog.Item terms) {
		return new MarketingConsentResponse(agreed, terms.version(), terms.summary());
	}
}
