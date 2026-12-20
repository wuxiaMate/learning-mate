# mobile.css

[원본 파일](../../../frontend/src/assets/styles/mobile.css)

경지별 배율로 전신의 키를 조정하고 발을 바닥에 맞추고 원형 초상의 확대율과 위치를 조정했다. 삼류에는 225% 확대율을 적용한다.

```css
/* 수정 - 전신 그림에 맞춘 배치 */
.world .hero {
  /* 정사각형 전신 그림의 발을 바닥 그림자 중앙에 맞춘다. */
  position: absolute;
  height: calc(min(34cqh, 78cqw) * var(--realm-size));
  bottom: 19%;
  left: 47%;
  /* 발끝 아래 투명 여백을 제외해 체격이 바뀌어도 바닥에 붙인다. */
  translate: 0 calc(3% + var(--foot-gap));
  transform: translateX(-50%);
  filter: drop-shadow(1px 3px 1px #402e291f);
}
/* 기존 구현 생략 */
.yard-portrait img {
  /* 투명 여백을 포함한 전신에서 얼굴과 어깨를 원 안에 맞춘다. */
  position: absolute;
  height: 310%;
  top: -6%;
  left: 50%;
  transform: translateX(-50%);
}
/* 기존 구현 생략 */
.yard-portrait[data-realm='SAMRYU'] img {
  height: 225%;
  top: -9%;
}
/* 기존 구현 생략 */
.world .hero {
    bottom: 29%;
  }
```
