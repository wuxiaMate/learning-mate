# yard-features.css

[원본 파일](../../../frontend/src/assets/styles/yard-features.css)

두 화면에서 공유하는 경지별 배율과 발 아래 여백을 정의하고 발을 회전 중심으로 설정했다. 실루엣은 카드 중앙에 맞춘다.

```css
/* 수정 - 전신 그림에 맞춘 배치 */
img[data-realm='SAMRYU'] { --realm-size: 0.68; --foot-gap: 4%; }
img[data-realm='IRYU'] { --realm-size: 0.77; --foot-gap: 3.4%; }
img[data-realm='ILRYU'] { --realm-size: 0.84; --foot-gap: 2.1%; }
img[data-realm='JEOLJEONG'] { --realm-size: 0.92; --foot-gap: 3.1%; }
img[data-realm='CHOJEOLJEONG'] { --realm-size: 1; --foot-gap: 3.3%; }
/* 초절정 이후에는 장식과 자세 차이만 보정해 성인 키를 유지한다. */
img[data-realm='HWAGYEONG'] { --realm-size: 0.98; --foot-gap: 2.8%; }
img[data-realm='HYEONGYEONG'] { --realm-size: 1; --foot-gap: 1.3%; }
img[data-realm='SAENGSAGYEONG'] { --realm-size: 0.99; --foot-gap: 2.7%; }

/* 정사각형 비율과 동작 애니메이션을 유지하고 발끝을 카드 하단에서 10px 위에 맞춘다. */
.growth-figure img {
  position: relative;
  width: calc(min(100%, 300px) * var(--realm-size));
  aspect-ratio: 1;
  translate: 0 calc(var(--foot-gap) - 10px);
  transform-origin: 50% calc(100% - var(--foot-gap));
}
/* 기존 구현 생략 */
.growth-silhouette-card img { position: absolute; height: 112px; top: 50%; left: 50%; translate: -50% -50%; filter: brightness(0) opacity(.72); }
```
