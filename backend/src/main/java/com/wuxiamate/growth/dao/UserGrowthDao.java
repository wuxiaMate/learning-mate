package com.wuxiamate.growth.dao;

import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.growth.entity.UserGrowth;

@Mapper
public interface UserGrowthDao {

	Optional<UserGrowth> findById(@Param("userId") UUID userId);

	int insert(UserGrowth growth);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
