package com.wuxiamate.user.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.user.dto.UserSettings;

@Mapper
public interface UserSettingsDao {

	Optional<UserSettings> findById(@Param("userId") UUID userId);

	String findTrainingSetup(@Param("userId") UUID userId, @Param("kind") String kind);

	int updateTrainingSetup(@Param("userId") UUID userId, @Param("kind") String kind,
			@Param("setup") String setup, @Param("version") int version, @Param("now") Instant now);

	int insert(UserSettings settings);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
