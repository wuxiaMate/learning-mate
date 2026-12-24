package com.wuxiamate.global.session;

import java.util.UUID;

import org.springframework.session.FindByIndexNameSessionRepository;

import com.wuxiamate.global.constant.SessionConst;

import jakarta.servlet.http.HttpSession;

/**
 * 로그인 사용자 세션 저장 로직 모음 (실제 로그인, 개발용 로그인 공용)
 */
public final class LoginSessions {

	private LoginSessions() {
	}

	/**
	 * 세션에 사용자 ID 저장
	 * - PRINCIPAL_NAME_INDEX_NAME: Spring Session JDBC가 따로 색인하는 값
	 * - 탈퇴 시 해당 사용자의 모든 브라우저 세션 일괄 삭제에 사용
	 */
	public static void store(HttpSession session, UUID userId) {
		session.setAttribute(SessionConst.LOGIN_USER_ID, userId);
		session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, String.valueOf(userId));
	}
}
