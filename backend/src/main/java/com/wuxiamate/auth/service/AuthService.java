package com.wuxiamate.auth.service;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.auth.dto.request.SignupTermsRequest;
import com.wuxiamate.auth.dto.response.OAuthCallbackResponse;
import com.wuxiamate.auth.dto.response.RecoveryResponse;
import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public interface AuthService {

	String startWithdrawal(UUID userId, HttpSession session);

	String authorizeUrl(OAuthProvider provider, HttpSession session);

	OAuthCallbackResponse callback(OAuthProvider provider, String code, String state,
			HttpServletRequest request);

	void agreeTerms(List<SignupTermsRequest.Agreement> agreements, HttpServletRequest request);

	boolean checkNickname(String nickname, HttpServletRequest request);

	UserResponse signup(String nickname, Occupation occupation, User.Sect sect, HttpServletRequest request);

	RecoveryResponse recovery(HttpServletRequest request);

	UserResponse restoreAccount(HttpServletRequest request);

	OAuthCallbackResponse restartAccount(HttpServletRequest request);
}
