# TrainingRecordController.java

[TrainingRecordController.java](../../../backend/src/main/java/com/wuxiamate/focus/controller/TrainingRecordController.java)

TrainingRecordController에서 수련록 서버 상세와 기록 보존을 처리한다.

변경된 구현을 아래에 표시했다.

```java

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

```

```java
@RequiredArgsConstructor
public class TrainingRecordController {
	private final TrainingRecordService service;

	@GetMapping("/{id}")
	public ApiResponse<TrainingRecord.Detail> detail(@LoginUser UUID userId, @PathVariable UUID id) {
		return ApiResponse.ok(service.detail(userId, id));
	}

	@GetMapping("/calendar")
	public ApiResponse<List<TrainingRecord.Day>> calendar(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth month) {
		return ApiResponse.ok(service.calendar(userId, month));
```
