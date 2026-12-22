package com.wuxiamate.room.dto.response;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

/** 입장자에게만 제공하는 방 현황과 실시간 좌석 */
public record RoomSnapshot(RoomSummary room, int roomVersion, String hostNickname, String nicknameRule, String pinnedNotice,
		String latestNotice, int studyingCount, int achievedCount, List<Seat> seats) {
	/** 멤버별 접속·영상·수련 현황 */
	public record Seat(UUID id, String nickname, String statusMessage, boolean host, boolean me,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, long todaySeconds, State state, int version) {
		/** 1. 재접속 대기 상태를 적용한 좌석 사본 반환 */
		public Seat disconnecting() {
			return withState(State.DISCONNECTING);
		}

		/** 1. 방에는 없지만 앱에 접속 중인 상태를 적용한 좌석 사본 반환 */
		public Seat online() {
			return withState(State.ONLINE);
		}

		/** 1. 상태만 바꾼 좌석 사본 반환 */
		private Seat withState(State changed) {
			return new Seat(id, nickname, statusMessage, host, me, displayMode, petLook, todaySeconds, changed, version);
		}
	}

	/** 좌석의 수련·자리 비움·대기·재연결·앱만 접속·오프라인 상태 (선언 순서 = 자리 정렬 순서) */
	public enum State {
		STUDYING, AWAY, IDLE, DISCONNECTING, ONLINE, OFFLINE
	}
}
