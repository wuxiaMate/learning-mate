# setup-rooms.spec.js

[원본 파일](../../../frontend/src/lib/__tests__/setup-rooms.spec.js)

참조 화면에 삭제된 초대 방식 문구가 다시 노출되면 실패한다.

```javascript
it('합동방 참조 화면에서 초대 링크 대신 방 목록을 안내해요', () => {
  const reference = sideReferences[32].markup
  expect(reference).not.toMatch(/초대 복사|초대 링크/)
  expect(reference).toContain('수련방 목록에서 입장')
})
```
