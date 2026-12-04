package com.wuxiamate.auth.dto.request;

// 가입 화면의 무호 입력 (소셜 계정 정보는 세션에서 조회)
public record SignupRequest(String nickname) {

}
