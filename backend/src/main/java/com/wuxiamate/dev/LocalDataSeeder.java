package com.wuxiamate.dev;


import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Profile("local")
@Component
@RequiredArgsConstructor
public class LocalDataSeeder implements ApplicationRunner{ // 서버 시작 직후 run() 1회 실행
	
	private final UserRepository userRepository;
	
	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		seed(User.signUp("테스트 계정 A", User.Sect.HWASAN));
		seed(User.signUp("테스트 계정 B", User.Sect.HWASAN));
		seed(User.devAdmin("admin")); 
	}

	private void seed(User user) {
		if (userRepository.existsByNickname(user.getNickname())) {
			return;
		}
		userRepository.save(user); 
		log.info("[local 시드] {} 생성 (userId={}, role={})", user.getNickname(), user.getId(), user.getRole());
	}
}
