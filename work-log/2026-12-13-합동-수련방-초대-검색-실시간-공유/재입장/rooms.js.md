# rooms.js

[원본 파일](../../../frontend/src/stores/rooms.js)

방의 최신 공지와 서버 응답을 받은 시각을 보관한다. 창을 다시 열면 새 조회 결과를 기준으로 시간을 표시한다.

## 주요 구현

```javascript
import { reactive, ref } from 'vue'
import { defineStore } from 'pinia'
import { useRoomMediaStore } from '@/stores/roomMedia'
import { ROOM_CATEGORY_LABELS } from '@/api/rooms'
// 기존 구현 생략
/**
 * 문파 합동 수련방 (그룹 스터디)
 * - 방 이름·비밀번호(선택)·카테고리·하루 목표·최대 30명·소개·공지·닉네임 규칙
 * - 입장 시 방 안 닉네임·상태 메시지·자리 모습(카메라 또는 영물) 설정
// 수정
 * - 서버 수련방과 기존 화면 예시를 구분하고 멤버별 순공 조회 시각을 보관
 */
export const ROOM_CAPACITY_MAX = 30
export const ROOM_STATUS_MAX = 30
export const ROOM_DESCRIPTION_MAX = 200
// 기존 구현 생략
export const useRoomsStore = defineStore('rooms', () => {
// 기존 구현 생략
  function applySnapshot(snapshot) {
    const room = rememberDirectoryRoom(snapshot.room)
    const myConsent = myProfile(room)?.cameraAgreed === true
// 기존 구현 생략
      memberCount: snapshot.room.memberCount,
      studying: snapshot.studyingCount,
      achieved: snapshot.achievedCount,
      pinnedNotice: snapshot.pinnedNotice,
// 수정
      latestNotice: snapshot.latestNotice,
      sampledAt: Date.now(),
      owner: snapshot.hostNickname,
      nicknameRule: snapshot.nicknameRule,
      passwordProtected: snapshot.room.passwordProtected,
      owned: snapshot.seats.some((seat) => seat.me && seat.host),
// 기존 구현 생략
})
```
