package com.wuxiamate.dev;

import java.time.Instant;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 비밀번호 없이 입장하는 계정 준비 (DevAuthController와 같은 프로필에서만 실행)
@Slf4j
@Profile({"local", "test-login"})
@Component
@RequiredArgsConstructor
public class LocalDataSeeder implements ApplicationRunner {

	private final UserDao userDao;
	private final AppTime appTime;
	private final Environment environment;

	/**
	 * 서버가 켜질 때 계정 준비
	 * 1. 테스트 계정 A·B·C 생성
	 * 2. local이면 관리자 계정(admin)도 생성
	 */
	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		Instant now = appTime.now();
		seed(User.signUp("테스트 계정 A", User.Sect.HWASAN, Occupation.UNIVERSITY_STUDENT, now));
		seed(User.signUp("테스트 계정 B", User.Sect.HWASAN, Occupation.EMPLOYEE, now));
		seed(User.signUp("테스트 계정 C", User.Sect.HWASAN, Occupation.JOB_SEEKER, now));
		if (environment.acceptsProfiles(Profiles.of("local"))) {
			seed(User.devAdmin("admin", now));
		}
	}

	// 1. 같은 무호가 있으면 그대로 두고, 없으면 생성
	private void seed(User user) {
		if (userDao.existsByNickname(user.getNickname())) {
			return;
		}
		userDao.insert(user);
		log.info("[계정 시드] {} 생성 (userId={}, role={})", user.getNickname(), user.getId(), user.getRole());
	}
}
