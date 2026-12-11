package com.wuxiamate.room;

import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RoomDao {
	List<RoomSummary> list(@Param("viewerId") UUID viewerId, @Param("category") RoomCategory category);
}
