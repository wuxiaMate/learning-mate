package com.wuxiamate.dev;

import java.time.Instant;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Profile("local")
@Component
@RequiredArgsConstructor
public class LocalDataSeeder implements ApplicationRunner {

	private final UserDao userDao;
	private final AppTime appTime;

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		Instant now = appTime.now();
		seed(User.signUp("테스트 계정 A", User.Sect.HWASAN, Occupation.UNIVERSITY_STUDENT, now));
		seed(User.signUp("테스트 계정 B", User.Sect.HWASAN, Occupation.EMPLOYEE, now));
		seed(User.signUp("테스트 계정 C", User.Sect.HWASAN, Occupation.JOB_SEEKER, now));
		seed(User.devAdmin("admin", now));
	}

	private void seed(User user) {
		if (userDao.existsByNickname(user.getNickname())) {
			return;
		}
		userDao.insert(user);
		log.info("[local 시드] {} 생성 (userId={}, role={})", user.getNickname(), user.getId(), user.getRole());
	}
}
