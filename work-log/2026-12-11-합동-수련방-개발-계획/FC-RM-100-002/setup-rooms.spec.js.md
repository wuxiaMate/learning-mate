# 새 방에 초대 코드가 없는지 검증

[setup-rooms.spec.js](../../../frontend/src/lib/__tests__/setup-rooms.spec.js)는 방을 만들었을 때의 프론트 상태를 검증한다. 방장과 첫 공지 동작을 확인하는 기존 테스트에 코드가 생성되지 않는다는 검사를 추가했다.

```javascript
import { describe, expect, it } from 'vitest'
import { useRoomsStore } from '@/stores/rooms'

describe('문파 합동 수련방', () => {
  it('방장은 비밀번호 없이 들어가고, 첫 공지가 고정돼요', () => {
    const rooms = useRoomsStore()
    // ... 기존 방 생성 생략
    expect(room).not.toHaveProperty('code') // 추가
    expect(room.notices[0]).toMatchObject({ text: '첫 공지', pinned: true })
  })
})
```
