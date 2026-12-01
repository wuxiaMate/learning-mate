package com.wuxiamate.auth.dto.request;

// 가입 화면에서 무호를 받는다. 소셜 계정 정보는 백엔드 세션에서 가져온다.
public record SignupRequest(String nickname) {

}
