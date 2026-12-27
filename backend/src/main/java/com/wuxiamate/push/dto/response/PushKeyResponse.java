package com.wuxiamate.push.dto.response;

/** 브라우저가 푸시 주소를 만들 때 쓰는 서버 공개 키, 설정하지 않았으면 null */
public record PushKeyResponse(String publicKey) {
}
