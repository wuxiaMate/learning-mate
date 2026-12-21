# 화산열공 2단계 캐릭터 배경 및 마크 제거

회색 배경과 우측 하단 제미나이 마크를 제거해 다른 배경 위에서 쓸 수 있는 투명 PNG를 만들었다.

## 작업 흐름과 변경 파일

1. [원본 PNG](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 2단계 캐릭터.png>)에서 배경의 투명도 정보와 반투명 마크를 확인했다.
2. 내장 image_gen으로 투명 배경 편집본을 만들었다. 편집본의 마스크와 원본의 캐릭터 영역을 대조하고 원본 해상도에서 캐릭터와 연결된 영역을 추출했다.
3. 마크와 배경 잔여물을 지우고 반투명 윤곽에 섞인 배경색을 주변 캐릭터 색으로 보정했다. [투명 PNG](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 2단계 캐릭터-투명.png>)를 원본 옆에 별도로 저장했다.

저장소에 이 기록만 추가했다. 코드 변경이나 파일 이동 및 삭제는 없다.

## 검증 결과

- 결과 파일을 다시 열어 2048×2048 크기와 32비트 알파 채널 형식을 확인했다. 원본 파일의 SHA-256 값은 작업 전후 동일했다.
- 원본에서 완전히 불투명한 760,489개 픽셀을 같은 위치에서 비교했다. 색상이나 투명도가 바뀐 픽셀은 0개였다.
- 우측 하단 248×248 영역 전체와 머리카락 안쪽, 양팔과 몸 사이, 다리 사이의 표본에서 알파값 0을 확인했다.
- 전신을 눈으로 확인해 머리카락 끝, 검 끝, 검집, 두 신발이 모두 남아 있음을 확인했다.

## 내장 도구에 사용한 편집 프롬프트

```text
Use case: background-extraction
Image 1 is the edit target. Perform a precise alpha cutout only. Remove the entire textured gray backdrop and the small white Gemini sparkle watermark in the bottom right, making them fully transparent. Keep the full original character, including every hair tip, both boots, complete sword down to its sharp tip and wooden scabbard, perfectly intact. Preserve the original pixels, facial expression, dark outlines, colors, shading, red flower on chest, scale, placement and square canvas. Clear all gaps between hair locks, arms, torso, legs and equipment to transparent. Clean antialiased edges without any pale fringe, glow, shadow, checkerboard or extra elements. Do not redraw, restyle, crop or reposition. Return a true transparent RGBA PNG.
```

## 후속 작업으로 1단계와 3~8단계 배경 및 마크 제거

2단계 작업을 나머지 7장에 적용했다. 원본 폴더에 아래 투명 PNG를 추가하고 2단계 결과는 유지했다.

| 단계 | 원본 | 새 파일 | 원본과 일치하는 완전 불투명 픽셀 수 |
| --- | --- | --- | ---: |
| 1 | [원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 1단계 캐릭터.png>) | [화산열공 1단계 캐릭터-투명.png](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 1단계 캐릭터-투명.png>) | 799,826 |
| 3 | [원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 3단계 캐릭터.png>) | [화산열공 3단계 캐릭터-투명.png](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 3단계 캐릭터-투명.png>) | 881,242 |
| 4 | [원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 4단계 캐릭터.png>) | [화산열공 4단계 캐릭터-투명.png](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 4단계 캐릭터-투명.png>) | 914,927 |
| 5 | [원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 5단계 캐릭터.png>) | [화산열공 5단계 캐릭터-투명.png](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 5단계 캐릭터-투명.png>) | 810,756 |
| 6 | [원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 6단계 캐릭터.png>) | [화산열공 6단계 캐릭터-투명.png](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 6단계 캐릭터-투명.png>) | 940,494 |
| 7 | [원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 7단계 캐릭터.png>) | [화산열공 7단계 캐릭터-투명.png](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 7단계 캐릭터-투명.png>) | 970,099 |
| 8 | [원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 8단계 캐릭터.png>) | [화산열공 8단계 캐릭터-투명.png](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 8단계 캐릭터-투명.png>) | 1,439,746 |

### 처리 과정과 검증

1. 내장 image_gen의 편집 결과와 원본 알파 채널을 대조했다. 캐릭터가 다시 그려지거나 효과가 진해지는 것을 막기 위해 원본 픽셀을 사용했다.
2. 1·3·4단계는 2단계와 같은 방식으로 외곽선을 정리했다. 5~8단계는 캐릭터와 떨어진 효과도 살리기 위해 우측 하단의 마크를 분리하고 알파값 4 이하의 희미한 배경 잔여물을 정리했다.
3. 파일을 다시 열어 8장 모두 2048×2048이며 우측 하단 248×248 영역이 전부 투명한 것을 확인했다. 원본에서 완전히 불투명한 픽셀은 색과 위치 및 투명도가 모두 일치했다. 5~8단계에서는 우측 하단 검사 영역 밖의 알파값 5 이상인 픽셀이 모두 원본과 일치했다.
4. 어두운 배경에 놓고 머리카락, 검 끝, 신발과 검빛, 연기, 나뭇잎, 꽃잎을 확인했다. 원본 8장과 기존 2단계 결과의 SHA-256 값은 작업 전후 동일했다. 코드 변경은 없다.

### 후속 편집 프롬프트

아래 공통 문장 뒤에 단계별 문장을 하나씩 붙여 각각 실행했다.

```text
Use case: background-extraction. Image 1 is the edit target. Extract this exact full character on true transparent RGBA, clear all leftover backdrop and remove the isolated small white Gemini sparkle mark in the bottom right corner. Keep the original drawing, face, costume, pose, all hair, equipment, silhouette, colors, composition and full square canvas. Preserve original alpha on fine details and any surrounding artistic effects. No new elements, no cropping, no checkerboard.
```

- 1단계 — Keep the hairpin and the full wooden practice sword.
- 3단계 — Keep the sword, scabbard and red ribbons.
- 4단계 — Keep the sword, scabbard, red ribbons and hanging ornament.
- 5단계 — Preserve the glowing sword, floating dust and pale swirls around the boots.
- 6단계 — Preserve the full sword and black and red smoke aura.
- 7단계 — Preserve the straw hat, flowing wind trails, leaves and swirls around the boots.
- 8단계 — Preserve the long white robes, floating petals, small sparks and colored luminous swirls.
