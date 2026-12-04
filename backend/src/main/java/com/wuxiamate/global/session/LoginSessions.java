package com.wuxiamate.global.session;

import java.util.UUID;

import org.springframework.session.FindByIndexNameSessionRepository;

import com.wuxiamate.global.constant.SessionConst;

import jakarta.servlet.http.HttpSession;

/**
 * 로그인한 사용자를 세션에 남기는 곳을 한 군데로 모아요 (실제 로그인, 개발용 로그인).
 */
public final class LoginSessions {

	private LoginSessions() {
	}

	/**
	 * 세션에 사용자 ID를 남겨요.
	 * PRINCIPAL_NAME_INDEX_NAME 은 Spring Session JDBC가 따로 색인하는 값이라,
	 * 나중에 탈퇴할 때 그 사용자의 모든 브라우저 세션을 한 번에 찾아 지울 수 있어요 (00 ERD v0.5 8장).
	 */
	public static void store(HttpSession session, UUID userId) {
		session.setAttribute(SessionConst.LOGIN_USER_ID, userId);
		session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, String.valueOf(userId));
	}
}
