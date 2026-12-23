-- 카메라 AI가 수련을 일시정지한 사유 추가: 얼굴이 보이지 않음 (뒤돌거나 얼굴을 묻음)
ALTER TABLE session_events
    DROP CHECK ck_session_events_reason,
    ADD CONSTRAINT ck_session_events_reason CHECK (reason IN (
        'LOW_LIGHT', 'OCCLUDED', 'CAMERA_LOST', 'OTHER',   -- UNKNOWN 사유
        'OFFLINE', 'CONNECTION_GAP', 'HIDDEN',             -- PAUSE 사유
        'PHONE_USE', 'HEAD_DOWN', 'EYES_CLOSED', 'FACE_HIDDEN'  -- PAUSE 사유 (카메라 AI)
    ));

ALTER TABLE focus_segments
    DROP CHECK ck_focus_segments_reason,
    ADD CONSTRAINT ck_focus_segments_reason CHECK (reason IN (
        'LOW_LIGHT', 'OCCLUDED', 'CAMERA_LOST', 'OTHER',
        'OFFLINE', 'CONNECTION_GAP', 'HIDDEN',
        'PHONE_USE', 'HEAD_DOWN', 'EYES_CLOSED', 'FACE_HIDDEN'
    ));
