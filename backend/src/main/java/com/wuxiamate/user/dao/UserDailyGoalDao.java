package com.wuxiamate.user.dao;

import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.user.entity.UserDailyGoal;

@Mapper
public interface UserDailyGoalDao {

	List<UserDailyGoal> findAllByUserIdOrderByEffectiveFromAsc(@Param("userId") UUID userId);

	int insert(UserDailyGoal goal);

	int upsert(UserDailyGoal goal);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
