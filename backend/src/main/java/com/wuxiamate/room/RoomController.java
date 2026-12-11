package com.wuxiamate.room;

import java.util.List;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {
	private final RoomDao roomDao;
	private final RoomService roomService;

	@GetMapping
	public ResponseEntity<ApiResponse<Directory>> list(@LoginUser UUID userId,
			@RequestParam(required = false) RoomCategory category) {
		List<RoomSummary> rooms = roomDao.list(userId, category);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new Directory(rooms, rooms.size())));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<RoomSummary>> create(@LoginUser UUID userId,
			@Valid @RequestBody RoomCreateRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(roomService.create(userId, request)));
	}

	public record Directory(List<RoomSummary> rooms, int totalCount) {
	}
}
