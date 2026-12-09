package com.wuxiamate.user.dao;

import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.user.entity.UserSettings;

@Mapper
public interface UserSettingsDao {

	Optional<UserSettings> findById(@Param("userId") UUID userId);

	int insert(UserSettings settings);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
