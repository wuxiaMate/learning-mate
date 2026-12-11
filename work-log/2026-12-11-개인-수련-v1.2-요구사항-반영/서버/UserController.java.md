# UserController.java

종류별 수련 환경 조회·저장 및 탈퇴 요청을 인증 계정에 연결한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/user/controller/UserController.java)

```java
// 추가 또는 수정

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

// ... 기존 구현 생략

// 추가 또는 수정

import com.wuxiamate.auth.dto.request.NicknameCheckRequest;
import com.wuxiamate.auth.dto.response.NicknameCheckResponse;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.user.dto.request.DailyGoalRequest;
import com.wuxiamate.user.dto.request.MarketingConsentRequest;
import com.wuxiamate.user.dto.request.TrainingSetupRequest;
import com.wuxiamate.user.dto.response.DailyGoalResponse;
import com.wuxiamate.user.dto.response.MarketingConsentResponse;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.service.DailyGoalService;
import com.wuxiamate.user.service.MarketingConsentService;
import com.wuxiamate.user.service.TrainingSetupService;
import com.wuxiamate.user.service.TrainingSetupService.SavedSetup;
import com.wuxiamate.user.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**

// ... 기존 구현 생략

// 추가 또는 수정
@RequiredArgsConstructor
public class UserController {

	private final UserService userService;
	private final TrainingSetupService trainingSetupService;

	@DeleteMapping
	public ResponseEntity<Void> withdraw(@LoginUser UUID userId, HttpServletRequest request) {
		userService.withdraw(userId);
		var session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/training-setup/{kind}")
	public ResponseEntity<ApiResponse<SavedSetup>> trainingSetup(@LoginUser UUID userId, @PathVariable SessionKind kind) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(trainingSetupService.get(userId, kind)));
	}

	@PutMapping("/training-setup/{kind}")
	public ApiResponse<SavedSetup> trainingSetup(@LoginUser UUID userId, @PathVariable SessionKind kind,
			@Valid @RequestBody TrainingSetupRequest request) {
		return ApiResponse.ok(trainingSetupService.save(userId, kind, request));
	}
	private final DailyGoalService dailyGoalService;
	private final MarketingConsentService marketingConsentService;

	// ------------------------------------------------------------
```
