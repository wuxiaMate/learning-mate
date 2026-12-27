package com.wuxiamate.sobaek;

import java.util.List;

import com.wuxiamate.sobaek.GuideClient.Answer;
import com.wuxiamate.sobaek.GuideClient.Destination;

/** 소백 서버가 답하지 못할 때 질문의 낱말로 대신 답하는 안내 */
final class KeywordGuide {

	/** 낱말과 안내 문구, 이동할 화면(없으면 null). 앞에 있는 안내를 먼저 사용 */
	private record Guide(List<String> keywords, String text, Destination destination) {
	}

	private static final List<Guide> GUIDES = List.of(
			guide("학습 도우미에서 시험을 고르면 공부법과 학습 자료를 볼 수 있어요.", "study-agent", "커리큘럼", "도우미", "추천", "자료"),
			guide("설정에서 일정 알림을 켜면 모든 일정을 시작 10분 전에 알려 드려요.", "settings", "알림", "알람"),
			guide("학습 도우미의 시험 일정에서 시험 정보를 찾거나 직접 추가할 수 있어요.", "exams", "시험", "자격증", "큐넷"),
			guide("설정의 과목 관리에서 과목을 추가하거나 이름과 색을 바꿀 수 있어요.", "taxonomy", "과목"),
			guide("수련록 달력에서 날짜를 누르고 + 버튼으로 일정을 추가해 보세요.", "records", "일정", "계획", "스케줄", "달력"),
			guide("수련에서 폐관 수련을 고른 뒤 카메라와 목표 시간을 정하면 시작할 수 있어요.", "prepare",
					"폐관", "시작", "공부", "집중", "카메라"),
			guide("퀘스트에서 오늘의 일일 퀘스트와 이번 주 주간 퀘스트를 확인하고 보상을 받으세요.", "quests", "퀘스트", "임무", "보상"),
			guide("영웅담에서 당신의 수련 이야기를 펼쳐 볼 수 있어요. 경지가 오르면 다음 장이 열려요.", "story",
					"영웅담", "이야기", "스토리", "만화"),
			new Guide(List.of("절기", "보너스", "이벤트"), "24절기 날에 마친 수련은 내공을 1.5배 받아요. 퀘스트 보상은 그대로예요.", null),
			guide("왼쪽 위 초상을 누르면 지금 단계와 익힌 동작, 내공 획득 내역을 볼 수 있어요.", "growth",
					"경지", "성장", "레벨", "단계", "내공"),
			guide("랭킹에서 화산파 문하생의 누적 내공과 이번 주 내공 순위를 볼 수 있어요.", "ranking", "랭킹", "순위", "등수"),
			guide("수련록에서 날짜를 누르면 그날 수련 기록을 볼 수 있어요.", "records", "기록", "수련록"),
			guide("통계에서 주간·월간 순공 흐름을 볼 수 있어요.", "stats", "통계", "순공"),
			new Guide(List.of("문파", "같이", "친구", "합동", "스터디", "수련방"),
					"연무장의 전각을 눌러 수련방을 찾거나 직접 만들 수 있어요.", new Destination("together", true, null)),
			guide("설정에서 하루 순공 목표와 무호를 바꿀 수 있어요.", "settings", "설정", "목표", "무호", "닉네임"));

	private KeywordGuide() {
	}

	private static Guide guide(String text, String panel, String... keywords) {
		return new Guide(List.of(keywords), text, new Destination(panel, false, null));
	}

	/**
	 * 질문에 맞는 안내 찾기
	 * 1. 공백을 뺀 질문에 낱말이 들어 있는 첫 안내와 이동할 화면 반환
	 * 2. 맞는 낱말이 없으면 물어볼 수 있는 예시 안내
	 */
	static Answer answer(String question) {
		String text = question.replaceAll("\\s+", "");
		return GUIDES.stream().filter(guide -> guide.keywords().stream().anyMatch(text::contains)).findFirst()
				.map(guide -> new Answer("guide", guide.text(), guide.destination()))
				.orElseGet(() -> new Answer("unknown",
						"지금은 짧은 안내만 할 수 있어요. '일정 추가', '퀘스트', '경지'처럼 물어봐 주세요.", null));
	}
}
