# TrainingRecordController.java

[TrainingRecordController.java](../../../backend/src/main/java/com/wuxiamate/focus/controller/TrainingRecordController.java)

TrainingRecordController에서 수련록 월간 달력을 처리한다.

변경된 구현을 아래에 표시했다.

```java
package com.wuxiamate.focus.controller;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.focus.service.TrainingRecordService;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/records")
@RequiredArgsConstructor
public class TrainingRecordController {
	private final TrainingRecordService service;

	@GetMapping("/calendar")
	public ApiResponse<List<TrainingRecord.Day>> calendar(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth month) {
		return ApiResponse.ok(service.calendar(userId, month));
	}

	@GetMapping
	public ApiResponse<List<TrainingRecord>> onDate(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate date) {
		return ApiResponse.ok(service.onDate(userId, date));
	}
}
```
