# setup-rooms.spec.js

[원본 파일](../../../frontend/src/lib/__tests__/setup-rooms.spec.js)

서버가 준 방 정보를 입장 준비용 상태에 기록할 때 방장·카테고리·인원과 비밀번호 비노출을 확인한다.

```javascript
import { useRoomsStore } from '@/stores/rooms'

describe('문파 합동 수련방', () => {
  it('서버에서 만들어진 방의 정원과 방장 여부를 입장 준비에 넘겨요', () => {
    // ... 방 요약 준비 생략
    expect(room).toMatchObject({ owned: true, category: '어학', goalHours: 3, capacity: 2 })
    expect(rooms.memberCount(room)).toBe(1)
    expect(room).not.toHaveProperty('password') // 추가
  })
})
```
