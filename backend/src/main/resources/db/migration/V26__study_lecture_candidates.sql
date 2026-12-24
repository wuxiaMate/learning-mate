-- 과목마다 영상을 하나만 저장한 이전 결과를 지난 검색으로 돌려, 다음 요청에서 후보 여러 개를 다시 찾게 한다.
UPDATE study_lectures SET searched_at = searched_at - INTERVAL 8 DAY;
