package com.wuxiamate.terms;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

/**
 * 현재 시행 중인 약관·개인정보 처리방침
 * - 본문: src/main/resources/terms/*.md (서버 시작 시 1회 읽기, 파일 없으면 시작 실패)
 * - 버전: 시행일 문자열, 본문을 바꾸면 버전도 함께 변경
 * - 버전이 바뀌면 이전 버전에 동의한 사용자는 재동의 대상
 */
@Component
public class TermsCatalog {

	/**
	 * 화면 표시 순서 = 목록 순서
	 * - summary: 동의 화면에 본문 없이 바로 보이는 핵심 내용 (없으면 null)
	 */
	private final List<Item> items = List.of(
			load(TermsType.SERVICE, "서비스 이용약관", "2026-12-24", "service.md", null),
			load(TermsType.PRIVACY, "개인정보 수집·이용", "2026-12-24", "privacy-consent.md",
					"소셜 계정 식별값, 이메일(제공 시), 무호, 직업, 수련 기록을 회원 관리와 서비스 제공에 쓰고 탈퇴 30일 뒤 파기해요. 카메라 화면은 판정 서버로 보내 집중 상태만 판정하고 저장하지 않아요."),
			load(TermsType.AGE_14, "만 14세 이상 확인", "2026-12-07", "age-14.md",
					"만 14세 미만은 가입할 수 없어요."),
			load(TermsType.MARKETING, "마케팅 정보 수신", "2026-12-07", "marketing.md",
					"이메일로 새 기능·이벤트 소식을 받아요. 설정에서 언제든 끌 수 있어요."));

	/** 동의 대상이 아닌 공개 문서 (누구나 볼 수 있게 게시) */
	private final Policy privacyPolicy = new Policy("개인정보 처리방침", "2026-12-24", read("privacy-policy.md"));

	public List<Item> items() {
		return items;
	}

	public Policy privacyPolicy() {
		return privacyPolicy;
	}

	/**
	 * 화면에서 받은 약관 결정 검사
	 * - 모든 항목에 한 번씩 답해야 함 (빠짐·중복 → 400 VALIDATION_FAILED)
	 * - 화면이 받은 버전 ≠ 현재 버전 → 409 TERMS_VERSION_OUTDATED (그 사이 약관 변경)
	 * - 필수 항목 미동의 → 400 REQUIRED_TERMS_NOT_AGREED
	 */
	public void verify(List<TermsDecision> decisions) {
		Map<TermsType, TermsDecision> byType = new EnumMap<>(TermsType.class);
		for (TermsDecision decision : decisions) {
			if (byType.put(decision.type(), decision) != null) {
				throw new BusinessException(ErrorCode.VALIDATION_FAILED);
			}
		}
		if (byType.size() != items.size()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}

		for (Item item : items) {
			if (!item.version().equals(byType.get(item.type()).version())) {
				throw new BusinessException(ErrorCode.TERMS_VERSION_OUTDATED);
			}
		}
		for (Item item : items) {
			if (item.type().required() && !byType.get(item.type()).agreed()) {
				throw new BusinessException(ErrorCode.REQUIRED_TERMS_NOT_AGREED);
			}
		}
	}

	private static Item load(TermsType type, String title, String version, String file, String summary) {
		return new Item(type, title, version, summary, read(file));
	}

	private static String read(String file) {
		try {
			return new ClassPathResource("terms/" + file).getContentAsString(StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("약관 파일을 읽을 수 없음: " + file, ex);
		}
	}

	/** 동의 항목 하나 (필수 여부는 TermsType 기준) */
	public record Item(TermsType type, String title, String version, String summary, String content) {
		public boolean required() {
			return type.required();
		}
	}

	/** 공개 문서 하나 */
	public record Policy(String title, String version, String content) {
	}
}
