package com.wuxiamate.push.dto;

import java.time.LocalDate;

/** 알림 내용. 같은 tag의 알림은 하나로 합쳐지고, date가 있으면 누를 때 그날 일정을 연다. */
public record PushMessage(String title, String body, String tag, LocalDate date) {
}
