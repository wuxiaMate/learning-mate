package com.wuxiamate.global.persistence;

import java.security.SecureRandom;
import java.util.UUID;

/** DB에 저장할 시간순 UUIDv7을 애플리케이션에서 생성한다. */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_SEQUENCE = 0xfff;
    private static long lastMillis = -1;
    private static int sequence;

    private UuidV7() {
    }

    public static synchronized UUID next() {
        long millis = System.currentTimeMillis();
        if (millis > lastMillis) {
            lastMillis = millis;
            sequence = 0;
        } else if (sequence == MAX_SEQUENCE) {
            // 같은 밀리초의 순번을 다 쓰면 논리 시각을 앞당겨 순서를 유지한다.
            lastMillis++;
            sequence = 0;
        } else {
            sequence++;
        }

        long mostSignificant = (lastMillis << 16) | 0x7000L | sequence;
        long leastSignificant = (RANDOM.nextLong() & 0x3fff_ffff_ffff_ffffL) | 0x8000_0000_0000_0000L;
        return new UUID(mostSignificant, leastSignificant);
    }
}
