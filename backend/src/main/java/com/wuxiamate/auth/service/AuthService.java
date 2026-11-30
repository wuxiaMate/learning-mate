package com.wuxiamate.auth.service;

import java.util.Optional;
import java.util.UUID;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;

import com.wuxiamate.auth.dto.response.OAuthCallbackResponse;
import com.wuxiamate.auth.oauth.OAuthClient;
import com.wuxiamate.auth.oauth.OAuthProfile;
import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.user.dto.response.UserResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Service
public class AuthService {
	private static final String OAUTH_STATE = "OAUTH_STATE";
    private static final String PENDING_SIGNUP = "PENDING_SIGNUP";

    private final OAuthClient oauthClient;
    private final AuthAccountService accounts;

    public AuthService(OAuthClient oauthClient, AuthAccountService accounts) {
        this.oauthClient = oauthClient;
        this.accounts = accounts;
    }

    public String authorizeUrl(OAuthProvider provider, HttpSession session) {
        String state = UUID.randomUUID().toString();
        String url = oauthClient.authorizeUrl(provider, state);
        synchronized (WebUtils.getSessionMutex(session)) {
            session.removeAttribute(PENDING_SIGNUP);
            session.setAttribute(OAUTH_STATE, new OAuthState(provider, state));
        }
        return url;
    }

    public OAuthCallbackResponse callback(OAuthProvider provider, String code, String state,
            HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        consumeState(session, provider, state);

        OAuthProfile profile = oauthClient.fetchProfile(provider, code, state);
        Optional<UserResponse> existing = accounts.loginIfRegistered(provider, profile);

        if (existing.isPresent()) {
            UserResponse user = existing.get();
            logIn(request, session, user.id());
            return OAuthCallbackResponse.loggedIn(user);
        }

        session.setAttribute(PENDING_SIGNUP,
                new PendingSignup(provider, profile.providerUserId(), profile.email()));
        return OAuthCallbackResponse.signupRequired(profile.nickname());
    }

	public UserResponse signup(String rawNickname, HttpServletRequest request) {
		String nickname = rawNickname == null ? "" : rawNickname.strip();
		int length = nickname.codePointCount(0, nickname.length());
		if (length < 2 || length > 12) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}

		HttpSession session = request.getSession(false);
		if (session == null || !(session.getAttribute(PENDING_SIGNUP) instanceof PendingSignup pending)) {
			throw new BusinessException(ErrorCode.SIGNUP_SESSION_EXPIRED);
		}

		UserResponse user;

		try {
			user = accounts.register(pending.provider(), pending.providerUserId(), pending.email(), nickname);
		}
		catch (DataIntegrityViolationException ex) {
			for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
				if (cause instanceof ConstraintViolationException constraint
						&& "uk_social_accounts_provider_user".equals(constraint.getConstraintName())) {
					session.removeAttribute(PENDING_SIGNUP);
					throw new BusinessException(ErrorCode.SOCIAL_ACCOUNT_ALREADY_LINKED);
				}
			}
			throw ex;
		}

		logIn(request, session, user.id());
		return user;
	}

	private void consumeState(HttpSession session, OAuthProvider provider, String state) {
		if (session == null) {
			throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
		}

		synchronized (WebUtils.getSessionMutex(session)) {
			if (!(session.getAttribute(OAUTH_STATE) instanceof OAuthState saved) || saved.provider() != provider
					|| !saved.state().equals(state)) {
				throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
			}
			session.removeAttribute(OAUTH_STATE);
		}
	}

	private void logIn(HttpServletRequest request, HttpSession session, Long userId) {
        request.changeSessionId();
        session.setAttribute(SessionConst.LOGIN_USER_ID, userId);
        session.removeAttribute(PENDING_SIGNUP);
    }

    private record OAuthState(OAuthProvider provider, String state) {
    }

    private record PendingSignup(OAuthProvider provider, String providerUserId, String email) {
    }
}
