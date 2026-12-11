# TrainingSetupService.java

수련 종류별 설정, 과목 소유권과 저장 버전을 검사한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/user/service/TrainingSetupService.java)

```java
// 추가 또는 수정
package com.wuxiamate.user.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dao.UserSettingsDao;
import com.wuxiamate.user.dto.UserSettings;
import com.wuxiamate.user.dto.request.TrainingSetupRequest;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class TrainingSetupService {
    private final UserDao userDao;
    private final UserSettingsDao settingsDao;
    private final SubjectDao subjectDao;
    private final JsonMapper json;
    private final AppTime appTime;

    public record Setup(Integer minutes, UUID subjectId, SessionPlace place, String track,
            int volume, String skyTime, boolean incense) {
    }

    public record SavedSetup(int version, Setup setup, String subjectName) {
    }

    @Transactional(readOnly = true)
    public SavedSetup get(UUID userId, SessionKind kind) {
        int version = settingsDao.findById(userId).map(UserSettings::getVersion).orElse(0);
        String raw = settingsDao.findTrainingSetup(userId, kind.name());
        Setup setup = raw == null ? null : json.readValue(raw, Setup.class);
        return response(userId, version, setup);
    }

    @Transactional
    public SavedSetup save(UUID userId, SessionKind kind, TrainingSetupRequest request) {
        if (!request.place().supports(kind)
                || (kind == SessionKind.SECLUSION && request.minutes() == null)
                || (kind == SessionKind.BREATHING && (request.minutes() != null || request.skyTime().equals("TARGET")))) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }
        userDao.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (request.subjectId() != null && subjectDao.findByIdAndUserId(request.subjectId(), userId).isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }
        var now = appTime.now();
        if (settingsDao.findById(userId).isEmpty()) {
            settingsDao.insert(UserSettings.defaults(userId, now));
        }
        var setup = new Setup(request.minutes(), request.subjectId(), request.place(), request.track(),
                request.volume(), request.skyTime(), request.incense());
        if (settingsDao.updateTrainingSetup(userId, kind.name(), json.writeValueAsString(setup), request.version(), now) != 1) {
            throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
        }
        return response(userId, request.version() + 1, setup);
    }

    private SavedSetup response(UUID userId, int version, Setup setup) {
        String name = setup == null || setup.subjectId() == null ? null
                : subjectDao.findByIdAndUserId(setup.subjectId(), userId).map(subject -> subject.getName()).orElse(null);
        return new SavedSetup(version, setup, name);
    }
}
```
