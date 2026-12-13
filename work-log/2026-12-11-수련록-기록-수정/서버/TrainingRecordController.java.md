# TrainingRecordController.java

[TrainingRecordController.java](../../../backend/src/main/java/com/wuxiamate/focus/controller/TrainingRecordController.java)

TrainingRecordController에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```java
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.focus.dto.request.EditTrainingRecordRequest;
import com.wuxiamate.focus.dto.request.TrainingRecordSearch;
import com.wuxiamate.focus.dto.response.TrainingRecord;
import com.wuxiamate.focus.service.TrainingRecordService;
import com.wuxiamate.global.annotation.LoginUser;
```

```java
	public ApiResponse<TrainingRecord.Detail> detail(@LoginUser UUID userId, @PathVariable UUID id) {
		return ApiResponse.ok(service.detail(userId, id));
	}

	@PatchMapping("/{id}")
	public ApiResponse<TrainingRecord> edit(@LoginUser UUID userId, @PathVariable UUID id,
			@Valid @RequestBody EditTrainingRecordRequest request) {
		return ApiResponse.ok(service.edit(userId, id, request));
	}

	@GetMapping("/search/dates")
	public ApiResponse<TrainingRecord.Dates> searchDates(@LoginUser UUID userId,
			@Valid @ModelAttribute TrainingRecordSearch criteria) {
		return ApiResponse.ok(service.searchDates(userId, criteria));
```
