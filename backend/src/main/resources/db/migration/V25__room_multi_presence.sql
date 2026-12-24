-- 여러 수련방에 동시에 입장할 수 있도록 '한 번에 한 방' 제약을 '방마다 한 번'으로 변경
CREATE UNIQUE INDEX uk_room_participations_present ON room_participations (present_user_id, room_id);
DROP INDEX uk_room_participations_one_room ON room_participations;

-- 수련방 영상 공유 종료: 진행 중인 입장의 영상 동의 해제
UPDATE room_participations SET video_consented_at = NULL
WHERE left_at IS NULL AND video_consented_at IS NOT NULL;
