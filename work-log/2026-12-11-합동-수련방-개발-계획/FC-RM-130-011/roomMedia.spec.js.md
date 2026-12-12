# roomMedia.spec.js

[원본 파일](../../../frontend/src/stores/__tests__/roomMedia.spec.js)

같은 입장 재연결, 미응답 소켓 만료, 다른 탭의 연결 교체를 고정 타이머로 검증한다.

```javascript
describe('수련방 소켓 복구', () => {
  it('다시 연결하는 소켓이 응답하지 않아도 2분 뒤 입장 만료를 표시해요', () => {
    const media = useRoomMediaStore()
    media.connect(entry)
    sockets[0].hello()
    sockets[0].drop()
    vi.advanceTimersByTime(120_000)
    expect(media.connectionState).toBe('expired') // 추가
    expect(sockets[1].closed).toBe(true)
  })
})
```
