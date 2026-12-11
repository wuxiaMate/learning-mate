# setup-rooms.spec.js

[원본 파일](../../../frontend/src/lib/__tests__/setup-rooms.spec.js)

탈퇴 성공 후 저장해 둔 서버 방과 사용자 자리가 삭제되는지 검사한다.

```javascript
it('계정 탈퇴 시 이전 계정의 접속과 방 캐시를 지워요', () => {
  // ... 서버 방 저장과 내 자리 입장 생략
  rooms.clearWithdrawnAccount()
  expect(rooms.joinedRoom).toBeNull()
  expect(rooms.getRoom(id)).toBeUndefined()
  expect(rooms.myProfile(rooms.getRoom('civil'))).toBeNull()
  expect(rooms.me.nickname).toBe('')
})
```
