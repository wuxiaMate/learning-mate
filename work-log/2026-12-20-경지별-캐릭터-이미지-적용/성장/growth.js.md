# growth.js

[원본 파일](../../../frontend/src/lib/growth.js)

경지 코드에서 동일한 이름의 WebP 주소를 구한다. 하수·중수·고수는 같은 그림을 쓴다.

```javascript
// 추가 - 경지 코드에서 동일한 이름의 WebP 주소를 구한다. 하수·중수·고수는 같은 그림을 쓴다.
// 경지 코드와 같은 파일명을 사용해 세부 단계가 바뀌어도 같은 외형을 유지한다.
export function realmImage(realm) {
  return new URL(`../assets/images/characters/${realm.code.toLowerCase()}.webp`, import.meta.url)
    .href
}
```
