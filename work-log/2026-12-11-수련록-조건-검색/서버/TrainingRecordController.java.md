# TrainingRecordController.java

[TrainingRecordController.java](../../../backend/src/main/java/com/wuxiamate/focus/controller/TrainingRecordController.java)

TrainingRecordController에서 수련록 조건 검색을 처리한다.

변경된 구현을 아래에 표시했다.

```java

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.focus.dto.request.TrainingRecordSearch;
import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.focus.service.TrainingRecordService;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/records")
```

```java
	public ApiResponse<TrainingRecord.Detail> detail(@LoginUser UUID userId, @PathVariable UUID id) {
		return ApiResponse.ok(service.detail(userId, id));
	}

	@GetMapping("/search/dates")
	public ApiResponse<TrainingRecord.Dates> searchDates(@LoginUser UUID userId,
			@Valid @ModelAttribute TrainingRecordSearch criteria) {
		return ApiResponse.ok(service.searchDates(userId, criteria));
	}

	@GetMapping("/search")
	public ApiResponse<List<TrainingRecord>> search(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate date,
			@Valid @ModelAttribute TrainingRecordSearch criteria) {
		return ApiResponse.ok(service.searchOnDate(userId, date, criteria));
	}

	@GetMapping("/calendar")
	public ApiResponse<List<TrainingRecord.Day>> calendar(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth month) {
		return ApiResponse.ok(service.calendar(userId, month));
```
