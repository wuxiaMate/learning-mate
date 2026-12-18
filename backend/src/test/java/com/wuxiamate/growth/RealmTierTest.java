package com.wuxiamate.growth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.enums.RealmTier;

/** 경지 구간 3등분에 따른 하수·중수·고수 판정 검증 */
class RealmTierTest {

	/**
	 * 1. 삼류(구간 1,000)의 시작은 하수, 1/3 지점(334) 직전까지 하수
	 * 2. 334부터 중수, 2/3 지점(667)부터 고수
	 * 3. 다음 경지 직전(999)까지 고수
	 */
	@Test
	void splitsRealmSpanIntoThirds() {
		assertThat(Realm.SAMRYU.tier(0)).isEqualTo(RealmTier.HASU);
		assertThat(Realm.SAMRYU.tier(333)).isEqualTo(RealmTier.HASU);
		assertThat(Realm.SAMRYU.tier(334)).isEqualTo(RealmTier.JUNGSU);
		assertThat(Realm.SAMRYU.tier(666)).isEqualTo(RealmTier.JUNGSU);
		assertThat(Realm.SAMRYU.tier(667)).isEqualTo(RealmTier.GOSU);
		assertThat(Realm.SAMRYU.tier(999)).isEqualTo(RealmTier.GOSU);
	}

	/**
	 * 1. 중간 경지는 다음 경지와의 내공 차이로 3등분
	 * 2. 최종 경지는 구간 40,000 기준으로 3등분하고 구간을 넘겨도 고수 유지
	 */
	@Test
	void usesNextRealmGapAndFixedFinalSpan() {
		assertThat(Realm.IRYU.tier(1_666)).isEqualTo(RealmTier.HASU);
		assertThat(Realm.IRYU.tier(1_667)).isEqualTo(RealmTier.JUNGSU);
		assertThat(Realm.SAENGSAGYEONG.tier(80_000)).isEqualTo(RealmTier.HASU);
		assertThat(Realm.SAENGSAGYEONG.tier(93_334)).isEqualTo(RealmTier.JUNGSU);
		assertThat(Realm.SAENGSAGYEONG.tier(500_000)).isEqualTo(RealmTier.GOSU);
	}
}
