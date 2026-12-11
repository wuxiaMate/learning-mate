package com.wuxiamate.room;

import java.util.List;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {
	private final RoomDao roomDao;

	@GetMapping
	public ResponseEntity<ApiResponse<Directory>> list(@LoginUser UUID userId,
			@RequestParam(required = false) RoomCategory category) {
		List<RoomSummary> rooms = roomDao.list(userId, category);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new Directory(rooms, rooms.size())));
	}

	public record Directory(List<RoomSummary> rooms, int totalCount) {
	}
}
