package com.wuxiamate.dev;

import java.util.UUID;

//로컬 개발 로그인에 사용할 기존 사용자의 무호를 받는다. 
public record DevLoginRequest(String nickname) {

}
