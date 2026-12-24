package com.wuxiamate.presence;

import java.util.UUID;

/** 회원의 앱 접속 여부가 바뀌었음을 알리는 이벤트 */
public record AppPresenceChanged(UUID userId) {
}
