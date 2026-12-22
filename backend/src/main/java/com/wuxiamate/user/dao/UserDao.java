package com.wuxiamate.user.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.user.dto.User;

@Mapper
public interface UserDao {

	List<User> findExpired(@Param("cutoff") Instant cutoff, @Param("after") String after);

	Optional<User> findById(@Param("userId") UUID userId);

	Optional<User> findByIdForUpdate(@Param("userId") UUID userId);

	Optional<User> findByIdForUpdateNowait(@Param("userId") UUID userId);

	Optional<User> findByNickname(@Param("nickname") String nickname);

	boolean existsByNickname(@Param("nickname") String nickname);

	boolean existsByNicknameLower(@Param("nickname") String nickname);

	boolean existsByNicknameLowerExcludingUser(@Param("nickname") String nickname, @Param("userId") UUID userId);

	int insert(User user);

	int updateNickname(@Param("user") User user, @Param("now") Instant now);

	int updateOccupation(@Param("user") User user, @Param("now") Instant now);

	int updateStatus(@Param("user") User user, @Param("now") Instant now);

	void deleteLoginSessions(@Param("userId") UUID userId);
	int deleteById(@Param("userId") UUID userId);
}
