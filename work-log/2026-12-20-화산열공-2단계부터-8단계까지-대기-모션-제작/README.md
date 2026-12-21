# 화산열공 2~8단계 대기 모션 제작

[1단계 기준 작업](../2026-12-20-화산열공-1단계-대기-모션-제작/README.md)과 같은 4초 길이의 투명 WebM을 단계별로 제작했다. 기존 1단계 파일은 변경하거나 이동하지 않았다.

## 직접 실행용 ComfyUI 워크플로와 안내

[5단계-파공검법.json](file:///C:/ssafy/hwasanImage/직접제작/5단계-파공검법.json)과 [사용법.txt](file:///C:/ssafy/hwasanImage/직접제작/사용법.txt)를 추가했다. 기존 화산열공 베기 워크플로의 사본에 take3의 입력과 프롬프트를 넣고 High 시드를 777002로 고정했다. 테스트 결과의 접두사는 `video/5단계/pagong_test`다. JSON 파싱, 17개 노드와 기존 생성 그래프의 연결 23개, 입력 파일 존재를 확인했다. 직접 실행용 사본으로 새 영상을 생성하지 않았다. 초록 배경 원본 이후의 합성과 앱 캡처는 별도 작업이다.

## 파공검법 재제작과 한손 내려베기 검증

이전 시안에서 팔꿈치 방향이 바뀌고 소매가 늘어나는 문제를 확인했다. 사용자가 지정한 attack A, attack B, 한손베기 동작을 바탕으로 ComfyUI에서 전신 동작을 두 번 생성했다. 그중 어깨 위로 검을 올린 뒤 발을 디디며 반대쪽까지 베는 동작을 채택했다. [제작 과정과 실행 코드](오라-효과/5단계-파공검법-한손베기.md)에 입력, 중간 산출물과 검증 방식을 기록했다.

| 파일 | 확인 결과 |
|---|---|
| [연무장 MP4](file:///C:/ssafy/hwasanImage/video/미리보기/hwasan_stage5_pagong_yard_00002.mp4) | 780×1704, 8.06초, 403프레임 |
| [검술 확대 MP4](file:///C:/ssafy/hwasanImage/video/미리보기/hwasan_stage5_pagong_slow_00002.mp4) | 748×760, 절반 속도, 65프레임 |
| [투명 검술 WebM](file:///C:/ssafy/hwasanImage/video/5단계/hwasan_stage5_pagong_00002.webm) | 936×936, 16fps, 4.06초, 65프레임 |

세 파일의 디코딩과 복사 전후 SHA-256 일치를 확인했다. WebM 65프레임 모두에 완전 투명과 불투명 픽셀이 있었다. 첫 장과 마지막 장의 인코딩 전 해시가 같았다. MP4에서 검을 들어 올리고 내리는 구간, 회수, 대기 복귀를 확대 확인했다. 검 회수 중 칼날이 짧게 보이고, 도포와 손 디테일에 일시적인 변화가 있다. 화면 오른쪽 발 일부는 영물에 가려진다. 로컬 브라우저에서만 테스트했다. 기존 대기 파일과 서비스 코드 변경, 커밋, 배포는 없었다.

## 5단계 파공검법과 연무장 테스트

5단계 대기 영상 `_00002.webm`의 한 주기가 끝나는 자세에 맞춰 검을 당기고 올려벤 뒤 복귀하는 파공검법을 만들었다. 로컬 연무장에 대기 2초, 검술 2.8초, 대기 2초를 이어서 표시한 뒤 프레임별 캡처로 MP4를 제작했다.

- [연무장 확인용 MP4](file:///C:/ssafy/hwasanImage/video/미리보기/hwasan_stage5_pagong_yard.mp4)는 780×1704, 25fps, 170프레임, 1,608,880바이트다.
- [파공검법 투명 WebM](file:///C:/ssafy/hwasanImage/video/5단계/hwasan_stage5_pagong_00001.webm)은 1024×1024, 25fps, 70프레임, 3,054,477바이트다.
- [제작 코드와 검증 과정](오라-효과/5단계-파공검법.md)에 검기 궤적, 동작 연결 기준과 테스트 환경을 기록했다.

Chrome 159 모바일 모의 환경에서 화면 왼쪽으로 검기가 넘어가지 않게 조정하고, 전환 직전과 직후의 자세와 발 위치를 검토했다. 두 파일을 다시 디코딩해 프레임 수와 WebM 투명도를 확인했다. MP4의 캐릭터 영역에서 연속 프레임의 평균 밝기 차이는 진입 1.16, 복귀 1.07, 검술 중 최대 8.19였다. 파일 복사 전후 SHA-256이 일치했다. 대기 영상과 서비스 코드는 변경하지 않았고 커밋과 배포는 하지 않았다.

## 연무장 5~8단계 오라 개선본 캡처

각 단계의 `_00002.webm`을 같은 구도에서 비교했다. 로컬 Vue 앱과 모의 계정을 사용해 Chrome 159 모바일 모의 화면(390×852, 배율 1.5)을 열었다. 테스트 브라우저에서만 기존 캐릭터 이미지 요소를 같은 클래스의 video 요소로 교체하고 재생을 확인한 뒤 0.72초에 전체 화면을 585×1278 PNG로 저장했다.

| 단계별 캡처 | 768×768 영상의 반투명 픽셀 수 | 확인한 효과 |
|---|---:|---|
| [5단계](file:///C:/ssafy/hwasanImage/video/미리보기/stage5-yard-00002.png) | 60,658 | 푸른 검기와 발밑 흙먼지 |
| [6단계](file:///C:/ssafy/hwasanImage/video/미리보기/stage6-yard-00002.png) | 83,023 | 붉은 기운과 불씨 |
| [7단계](file:///C:/ssafy/hwasanImage/video/미리보기/stage7-yard-00002.png) | 94,378 | 몸을 두르는 바람과 잎사귀 |
| [8단계](file:///C:/ssafy/hwasanImage/video/미리보기/stage8-yard-00002.png) | 164,572 | 분홍빛 기운과 꽃잎 |

네 영상 모두 좌상단과 우하단 50×50 영역이 완전히 투명했고 오라를 통해 연무장 배경이 보였다. 네 캡처의 복사 전후 해시가 일치했다. 테스트 서버와 브라우저를 종료했다. 실기기 검증, 서비스 코드 변경, 커밋 및 배포는 하지 않았다.

## 연무장에서 5단계 WebM 투명도 확인

로컬 Vue 앱의 연무장에 기존 E2E 모의 계정으로 진입했다. 현재 YardView는 정지 이미지를 사용한다. Chrome 159의 모바일 화면 모의 환경(390×852, 배율 1.5)에서만 캐릭터 이미지 요소를 같은 CSS 클래스의 video 요소로 바꾸고 5단계 00003 WebM을 재생했다. 서비스 코드와 설정은 변경하지 않았고 커밋하거나 배포하지 않았다.

저장한 화면은 [0.72초](file:///C:/ssafy/hwasanImage/video/미리보기/stage5-yard-0.72.png), [1.64초](file:///C:/ssafy/hwasanImage/video/미리보기/stage5-yard-1.64.png), [2.44초](file:///C:/ssafy/hwasanImage/video/미리보기/stage5-yard-2.44.png)다. 세 시점 모두 브라우저가 디코딩한 영상의 왼쪽 위 50×50픽셀이 완전히 투명했다. 0.72초에 검 주변과 발밑에서 각각 12,400개와 17,585개의 반투명 픽셀을 확인했다. 배경이 정상적으로 비치며 밝은 바닥에서 먼지는 희미하다. 실기기나 다른 브라우저는 시험하지 않았다.

## 5단계 WebM 재생 화면 차이 확인

사용자가 보낸 화면에서 검기와 흙먼지가 불투명하게 보인 원인을 확인하려고 [5단계 수정본](file:///C:/ssafy/hwasanImage/video/5단계/hwasan_stage5_idle_00003.webm)의 0.72초 지점을 두 방식으로 디코딩했다. 파일 해시는 제작 당시와 같았고 두 경우 모두 검은 배경을 사용했다.

- `libvpx-vp9`은 알파 채널이 있는 `yuva420p`를 출력했다. 검기와 흙먼지가 옅게 보였다.
- FFmpeg 내장 `vp9`은 `yuv420p`를 출력했다. 알파 채널이 빠지자 사용자 화면과 같은 하늘색과 갈색의 불투명한 영역이 나타났다. 실제 사용한 재생기는 확인하지 않았다.

[검은 배경 확인용 MP4](file:///C:/ssafy/hwasanImage/video/미리보기/hwasan_stage5_idle_00003_black.mp4)를 추가했다. 투명도를 적용한 후 배경과 합성해 H.264로 저장했다. 768×768, 25fps, 4초, 100프레임, 594,938바이트이며 다시 디코딩해 같은 시점의 검기와 먼지를 확인했다. 투명 WebM, 앱 코드, 기본 재생기 설정은 변경하지 않았다.

## 5단계 검기와 흙먼지 재작업

5단계의 호흡과 눈 깜빡임은 유지하고 검기와 흙먼지를 다시 만들었다. 칼날 가까이에서 푸른 기운이 얇게 흩어지고, 바람이 불 때 발밑 흙먼지가 화면 오른쪽으로 낮게 쓸린다. 5단계의 이전 두 버전, 다른 단계와 기존 미리보기는 그대로 두었다.

- [5단계 투명 WebM](file:///C:/ssafy/hwasanImage/video/5단계/hwasan_stage5_idle_00003.webm)은 1,355,591바이트다. 768×768, 초당 25프레임, 4초, 무음이다.
- [전후 비교 MP4](file:///C:/ssafy/hwasanImage/video/미리보기/hwasan_stage5_idle_v2-v3.mp4)는 2,557,083바이트다. 왼쪽은 이전 버전, 오른쪽은 수정 버전이다. 전반 4초는 전신을, 후반 4초는 검과 발밑을 확대해 보여준다. 비교용으로 어두운 배경을 넣었다.
- [5단계 효과 제작 과정과 코드](오라-효과/5단계-검기-흙먼지.md)에 원본 분리, 움직임 계산, 인코딩 방법을 기록했다.

투명 WebM을 다시 디코딩해 100프레임 모두에서 네 모서리의 완전 투명, 효과의 반투명 영역, 몸통의 불투명도를 확인했다. 56·61·68번 프레임에서 눈을 감았다 뜨는 모습도 확인했다. 마지막과 첫 프레임의 평균 변화량은 0.3250으로 영상 내 연속 프레임 최대 변화량 0.7673보다 작았다. 밝고 어두운 배경에서 검기와 먼지의 범위를 검토했다. 비교 영상은 1344×728, 25fps, 8초, 200프레임으로 디코딩했다. 두 파일 모두 복사 전후 SHA-256이 일치했다. 앱 내 재생은 확인하지 않았다.

## 결과물

[1~8단계 비교용 WebM](file:///C:/ssafy/hwasanImage/video/미리보기/hwasan_idle_1-8.webm)은 위쪽에 1~4단계, 아래쪽에 5~8단계를 배치했다. 1280×640으로 축소한 검토용 파일이며 실제 앱에는 각 단계의 768×768 개별 파일을 사용한다.

| 단계 | 입력 | 새 파일 | 크기(바이트) |
|---|---|---|---:|
| 2 | [투명 원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 2단계 캐릭터-투명.png>) | [2단계/hwasan_stage2_idle_00001.webm](file:///C:/ssafy/hwasanImage/video/2단계/hwasan_stage2_idle_00001.webm) | 495,434 |
| 3 | [투명 원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 3단계 캐릭터-투명.png>) | [3단계/hwasan_stage3_idle_00001.webm](file:///C:/ssafy/hwasanImage/video/3단계/hwasan_stage3_idle_00001.webm) | 600,698 |
| 4 | [투명 원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 4단계 캐릭터-투명.png>) | [4단계/hwasan_stage4_idle_00001.webm](file:///C:/ssafy/hwasanImage/video/4단계/hwasan_stage4_idle_00001.webm) | 672,404 |
| 5 | [투명 원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 5단계 캐릭터-투명.png>) | [5단계/hwasan_stage5_idle_00001.webm](file:///C:/ssafy/hwasanImage/video/5단계/hwasan_stage5_idle_00001.webm) | 1,054,720 |
| 6 | [투명 원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 6단계 캐릭터-투명.png>) | [6단계/hwasan_stage6_idle_00001.webm](file:///C:/ssafy/hwasanImage/video/6단계/hwasan_stage6_idle_00001.webm) | 762,011 |
| 7 | [투명 원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 7단계 캐릭터-투명.png>) | [7단계/hwasan_stage7_idle_00001.webm](file:///C:/ssafy/hwasanImage/video/7단계/hwasan_stage7_idle_00001.webm) | 1,613,336 |
| 8 | [투명 원본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 8단계 캐릭터-투명.png>) | [8단계/hwasan_stage8_idle_00001.webm](file:///C:/ssafy/hwasanImage/video/8단계/hwasan_stage8_idle_00001.webm) | 1,242,690 |

개별 파일 7개는 총 6,441,293바이트다. 미리보기는 별도로 1,311,460바이트다.

## 작업 과정

1. 눈의 위치, 눈꺼풀의 곡선, 얼굴의 명암을 각각 확인해 약 2.4초에 양쪽 눈이 한 번 닫혔다 열리도록 했다. 7단계는 삿갓 아래의 그늘을 반영했다.
2. 캐릭터별 목, 허리, 손목, 검 끝의 좌표에 맞춰 어깨와 가슴이 올라갈 때 머리와 팔이 조금 늦게 움직이도록 했다. 검을 든 2~7단계와 팔을 내린 8단계에 다른 동작을 적용했다. 검기, 연기, 나뭇잎과 꽃잎은 원본을 사용했다.
3. 1단계와 같은 방식으로 직접 프레임을 계산하고 ComfyUI에 포함된 FFmpeg를 사용해 VP9, yuva420p, CRF 18, 무음으로 인코딩했다. WebM의 반복 재생은 앱이나 재생기에서 설정한다.
4. 각 결과물을 검증한 다음 단계별 폴더에 복사하고 SHA-256 값이 일치하는지 확인했다. 앱과 ComfyUI 설정은 변경하지 않았다.

## 검증

- 7개 파일 모두 libvpx-vp9으로 디코딩했을 때 768×768, 25fps, 4.00초, 100프레임이었다. 총 700프레임에서 네 모서리는 투명했고 화면 안쪽의 반투명 픽셀도 확인했다.
- 제작 단계에서 각 영상의 시작점과 4초 끝점이 바이트 단위로 동일했다. 재생 시 끝점이 중복되지 않도록 0~99번 프레임만 저장했다. 디코딩한 영상에서 마지막과 첫 프레임 사이의 평균 변화량은 일곱 영상 모두 각 영상 내 최대 연속 프레임 변화량보다 작았다.
- 인코딩 전 단계별 발 영역 238×74의 프레임 해시가 100장 모두 일치했다. 디코딩한 56·61·68번 프레임을 확대해 눈을 뜨고 감았다가 다시 뜨는 동작을 확인했다.
- 단계별 영상으로 만든 비교용 WebM도 4초, 25fps, 알파 채널과 전신 구도를 확인했다. 실제 앱에서의 재생은 이번 작업에 포함하지 않았다.

## 5~8단계 오라 움직임 보완

기존 버전에서는 캐릭터 주변의 오라까지 호흡에 맞춰 움직였다. 기존 프레임에서 캐릭터 동작을 유지하고 검기, 먼지, 불씨, 나뭇잎, 꽃잎이 서로 다른 속도와 방향으로 흐르도록 보완했다. 각 단계 폴더에 `_00002.webm`을 추가했다. 기존 `_00001.webm`과 처음 만든 1~8단계 미리보기는 유지했다.

[변경 전후 비교 영상](file:///C:/ssafy/hwasanImage/video/미리보기/hwasan_idle_aura_before_after.webm)에서 위쪽은 기존 버전, 아래쪽은 개선본이다. 왼쪽부터 5~8단계다. 비교용 영상은 어두운 배경을 넣었고 개별 파일은 투명한 VP9 WebM이다.

| 단계 | 개선본 | 효과 | 크기(바이트) |
|---|---|---|---:|
| 5 | [hwasan_stage5_idle_00002.webm](file:///C:/ssafy/hwasanImage/video/5단계/hwasan_stage5_idle_00002.webm) | 검날을 따라 흐르는 냉기와 빛, 소용돌이치는 먼지 | 2,191,229 |
| 6 | [hwasan_stage6_idle_00002.webm](file:///C:/ssafy/hwasanImage/video/6단계/hwasan_stage6_idle_00002.webm) | 위로 피어오르는 붉은 기운과 불씨 | 2,165,694 |
| 7 | [hwasan_stage7_idle_00002.webm](file:///C:/ssafy/hwasanImage/video/7단계/hwasan_stage7_idle_00002.webm) | 바람을 타고 회전하는 나뭇잎과 흰 궤적 | 4,109,278 |
| 8 | [hwasan_stage8_idle_00002.webm](file:///C:/ssafy/hwasanImage/video/8단계/hwasan_stage8_idle_00002.webm) | 보라색과 금색 빛줄기, 흩날리는 꽃잎과 반짝임 | 2,444,439 |

### 제작 및 검증 결과

1. 캐릭터와 오라가 겹친 원본에서 몸의 불투명한 영역을 기준으로 효과가 닿는 범위를 조절했다. 옷과 칼에 직접 그려진 효과는 유지하고 그 위에 빛이 지나가게 했다. [오라 처리와 인코딩 코드](오라-효과/제작-과정.md)에 사용한 절차를 기록했다.
2. 나뭇잎과 꽃잎을 떼어낸 자리는 주변 색과 투명도를 이용해 채웠다. 중간 시안에서 8단계 빛줄기가 눈을 가리던 부분을 머리 뒤로 보내고 꽃잎 주변의 사각형 잔상을 수정했다.
3. 제작 프레임을 기존 버전과 비교했을 때 4개 영상 400프레임의 얼굴 42×28 및 장화 13×13 표본에 달라진 픽셀이 없었다. 각 영상의 0초와 4초 시점이 바이트 단위로 일치했다.
4. 출력 파일 4개를 libvpx-vp9으로 디코딩했다. 모두 768×768, 25fps, 100프레임, 4.00초였다. 매 프레임 네 모서리가 투명하고 반투명 픽셀이 존재했다. 끝에서 처음으로 넘어갈 때의 평균 변화량은 각 영상 안에서 가장 큰 연속 프레임 변화량보다 작았다.
5. 어두운 배경과 밝은 배경에서 프레임을 검토했다. 전후 비교 영상도 100프레임, 4.00초로 디코딩됐고 단계별 저장본 및 비교본의 SHA-256이 검증 파일과 각각 일치했다. 앱 코드는 수정하지 않았다.

<details>
<summary>프레임 생성과 인코딩에 사용한 코드</summary>

별도 실행 파일을 설치하지 않고 PowerShell에서 아래 코드를 실행했다. 결과를 검증한 뒤 위 표의 폴더로 복사했다.

```powershell
$ErrorActionPreference='Stop'; $root='C:\AI\ComfyUI_windows_portable'; $app=Join-Path $root ComfyUI; $py=Join-Path $root python_embeded; $src='C:\Users\Unpack\Desktop\화산파 캐릭터\화산열공 1단계 캐릭터-투명.png'; $out='C:\ssafy\hwasanImage\video'; $ff=(Get-ChildItem -LiteralPath "$py\Lib\site-packages\imageio_ffmpeg\binaries" -Filter '*.exe').FullName; $tmp='C:\Users\Unpack\.codex\generated_images\01a29205-ba64-71d3-a6f4-50bbce9abe19\idle-2-8'; $levels=2..8
if(!(Test-Path -LiteralPath $tmp)){New-Item -ItemType Directory -Path $tmp|Out-Null}
function Get-StageSource([int]$n){$src.Replace("1단계","$($n)단계")}

Add-Type -AssemblyName System.Drawing
function Read-AlphaBitmap($path) {
$b=[Drawing.Bitmap]::FromFile($path)
$w=$b.Width;$h=$b.Height
$rect=[Drawing.Rectangle]::new(0,0,$w,$h)
$data=$b.LockBits($rect, [Drawing.Imaging.ImageLockMode]::ReadOnly,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
$bytes=[byte[]]::new($w*$h*4)
[Runtime.InteropServices.Marshal]::Copy($data.Scan0,$bytes,0,$bytes.Length)
$b.UnlockBits($data);$b.Dispose()
return ,$bytes
}
function Write-Frame([byte[]]$pixels,[int]$size,[string]$file){
$bmp=[Drawing.Bitmap]::new($size,$size,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
$box=[Drawing.Rectangle]::new(0,0,$size,$size)
$bits=$bmp.LockBits($box,[Drawing.Imaging.ImageLockMode]::WriteOnly,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
[Runtime.InteropServices.Marshal]::Copy($pixels,0,$bits.Scan0,$pixels.Length)
$bmp.UnlockBits($bits)
$bmp.Save($file,[Drawing.Imaging.ImageFormat]::Png);$bmp.Dispose()
}
Add-Type -TypeDefinition @'
using System;
using System.Threading.Tasks;
using System.IO;
public static class StageMotion {
 const int W=2048,D=768;
 static double S(double l,double r,double x){var a=Math.Clamp((x-l)/(r-l),0.0,1.0);return a*a*(3-2*a);}
 static double Mix(double a,double b,double t){return a+(b-a)*t;}
 static int[] Y0={0,0,205,163,155,125,62,123,88};
 static double[][] eye={
 // x0,x1, top edge and bottom edge at 1/6 intervals, closed start / end / arc, lash width
 new double[]{21,88,40,31,26,25,28,34,47,45,63,74,81,83,82,69,52,60,12,7.8},
 new double[]{155,238,38,26,21,19,20,25,35,59,71,77,77,72,59,37,58,47,13,8.4},
 new double[]{49,110,32,28,26,27,29,34,49,35,48,60,65,67,63,52,39,53,9,6.6},
 new double[]{167,241,40,27,25,21,19,20,24,51,60,62,63,58,45,25,50,33,10,6.8},
 new double[]{57,119,30,26,25,25,27,32,46,33,48,55,58,57,54,47,37,47,7,6.5},
 new double[]{176,251,37,26,24,20,18,19,22,47,53,54,54,51,41,23,45,30,8.3,6.5},
 new double[]{83,130,31,29,28,28,30,34,40,34,44,52,55,54,51,47,36,45,6.8,5.2},
 new double[]{170,227,42,32,28,25,23,23,24,45,49,51,50,45,36,26,43,30,7,5.6},
 new double[]{83,129,31,30,29,29,29,31,39,33,41,45,46,45,43,40,33,39,5.7,4.3},
 new double[]{168,218,37,29,26,24,23,24,25,40,41,41,41,40,34,26,37,28,5.0,4.3},
 new double[]{85,130,24,23,22,22,23,26,33,27,37,41,42,41,39,35,28,34,6,4.8},
 new double[]{168,217,31,26,22,20,19,19,20,35,37,38,39,37,30,21,33,23,6.2,4.8},
 new double[]{90,131,27,25,25,25,25,26,34,29,35,39,40,40,38,35,30,35,4.8,4.1},
 new double[]{168,213,33,27,24,23,23,24,23,36,37,38,38,36,31,24,34,26,5,4.2}};
 static int Pos(int s,int x,int y){return ((200+Y0[s]+y)*W+870+x)*4;}
 static double Curve(double[] a, int offset,double v){
   double t=v*6;int i=Math.Min(5,(int)t);t-=i;
   double p=a[offset+Math.Max(0,i-1)],q=a[offset+i],r=a[offset+i+1],u=a[offset+Math.Min(6,i+2)];
   return q+.5*t*(r-p+t*(2*p-5*q+4*r-u+t*(3*(q-r)+u-p)));
 }
 public static byte[] Lids(byte[] orig,int s,double t){
   if(t<=.001)return orig;
   var frame=(byte[])orig.Clone();
   for(int side=0;side<=1;side++){
    var e=eye[(s-2)*2+side];
    double size=e[19]/6.0;
    for(int x=(int)e[0]-4;x<=e[1]+4;x++){
     double v=Math.Clamp((x-e[0])/(e[1]-e[0]),0,1),z=4*v*(1-v),outer=side==1?v:1-v;
     double top=Curve(e,2,v),bottom=Curve(e,9,v);
     double close=Mix(e[16],e[17],v)+z*e[18];
     double open=top+e[19]*.65;
     double line=Mix(open,close,t);
     double lower=Mix(bottom,close,t*t);
     double thickness=e[19]*(.58+.43*outer+.30*z)*S(-.015,.23,outer)*S(1.025,.88,outer);
     double sideMask=S(e[0]-2.4,e[0]+.6,x)*S(e[1]+2.4,e[1]-.4,x);
     double[] skin=new double[3];
     int xs=(int)Math.Round(Mix(e[0]+(e[1]-e[0])*.18,e[1]-(e[1]-e[0])*.18,v));
     for(int k=-2;k<=2;k++){
      int p=Pos(s,xs+k,(int)Math.Ceiling(Math.Max(e[11],e[12]))+(s==7?4:6));
      for(int c=0;c<3;c++)skin[c]+=orig[p+c]*.2;
     }
     for(int y=(int)top-8;y<=bottom+12;y++){
      int p=Pos(s,x,y);double mask=sideMask*S(top-3*size-1,top-.75,y)*S(bottom+5*size+2,bottom+.5,y);
      if(mask==0)continue;
      double shade=(s==7?.58:1)*(.4+z*.6)*(Math.Exp(-Math.Pow((y-line+3*size)/(5.7*size),2))*S(line+2*size,line-1*size,y)+.36*Math.Exp(-Math.Pow((y-line+8.5*size)/(1.55*size),2)));
      double cover=t>.96?1:Math.Max(S(line+.55,line-1,y),S(lower-1,lower+1.25,y)*S(.10,.62,t));
      cover=Math.Max(cover,1-S(.0,.10,Math.Min(v,1-v)));
      double ink=S(thickness*.5+.76,thickness*.5-.55,Math.Abs(y-line))*S(e[0]-.5,e[0]+2,x)*S(e[1]+.5,e[1]-2,x);
      for(int c=0;c<3;c++){
       double face=skin[c]-(c==2?9:23)*shade;
       double col=Mix(orig[p+c],face,cover*mask*S(.0,.22,t));
       col=Mix(col,c==2?46:c==1?20:17,ink*S(.0,.23,t));
       frame[p+c]=(byte)Math.Clamp(col+.5,0,255);
      }
     }
    }
   }
   return frame;
 }
 
 static double[] neck={0,0,146,133,129,118,102,114,106};
 static double[] belt={0,0,240,232,229,224,208,225,210};
 static double[] wristX={0,0,189,190,190,190,187,188,184};
 static double[] wristY={0,0,285,286,282,281,275,280,282};
 static double[] tipX={0,0,85,78,79,74,84,89,184};
 static double[] tipY={0,0,398,414,409,421,445,447,350};
 static double[] breaths={0,0,1.00,.94,.91,.98,.86,.89,.83};
 static double Breath(double t){
    double a=t*Math.PI*2;
    return .5-.5*Math.Cos(a+.25*(1-Math.Cos(a))+.035*Math.Sin(2*a));
 }
 static double Blink(double f){return S(58.1,60.8,f)*S(65.7,61.9,f);}
 public static byte[] Render(byte[] orig,int s,int index){
   var a=Lids(orig,s,Blink(index));
   var dest=new byte[D*D*4];
   double t=(index%100)/100.0, f=(double)W/D;
   double c=Breath(t), h=Breath(t-.029), arm=Breath(t-.049), grip=Breath(t-.068), drape=Breath(t-.09), hair=Breath(t-.119);
   double theta=(h-.16)*.009, swing=(drape-.18)*(s>=5?.018:.024);
   double side=Math.Sin(2*Math.PI*t)*.72, blink=Blink(index);
   double N=neck[s], B=belt[s], Xw=wristX[s], Yw=wristY[s], strength=breaths[s];
   double slope=(Xw-tipX[s])/(tipY[s]-Yw);
   double flow=Math.Sin(2*Math.PI*(t-.15)), draft=Math.Sin(2*Math.PI*(t-.24));
   Parallel.For(0,D,new ParallelOptions {MaxDegreeOfParallelism=6},yy=>{
    double y0=(yy+.5)*f-.5, y=y0*.25;
    double upper=S(B+50,N+8,y), shoulder=S(N-6,N+28,y)*S(B+12,N+40,y);
    double baseMove=side*upper, torsoLift=-strength*c*(5.35*upper+1.65*shoulder);
    double ang=S(N+30,Yw-27,y);
    double hairTime=S(N-70,N+23,y);
    double fixedLegs=S(450,383,y);
    for(int xx=0;xx<D;xx++){
     double x0=(xx+.5)*f-.5,x=x0*.25;
     double dx=0,dy=0;
     if(y<486){
      double radial=Math.Clamp((x-256)/47,-1,1);
      dx=baseMove+radial*2.15*c*shoulder;
      dy=torsoLift-1.14*drape*S(B-44,B,y)*S(B+124,B+10,y);
      double shoulderW=S(N+5,N+51,y);
      double L=S(232-6*ang,204-4*ang,x)*shoulderW;
      double R=S(278+9*ang,312-4*ang,x)*shoulderW;
      double upArm=arm*strength;
      double pull=Mix(3.45*upArm,1.90*grip,ang);
      double armLift=Mix(torsoLift,-2.82*grip,ang);
      if(s<8){
       double blade=S(Yw-60,Yw-8,y);
       double dist=x-Xw+slope*(y-Yw);
       double influence=S(51,22,dist)*S(85,30,-dist);
       L=Mix(L,influence,blade)*S(tipY[s]+23,tipY[s]+7,y);
       double moveHand=Mix(-pull,-1.6*grip-swing*(y-Yw),blade);
       double moveVert=Mix(armLift,-2.55*grip+swing*(x-Xw),blade);
       dx=Mix(dx,side+moveHand,L);
       dy=Mix(dy,moveVert,L);
      }else{
       L*=S(338,294,y);
       dx=Mix(dx,side-pull,L);
       dy=Mix(dy,armLift,L);
      }
      R*=S(343,300,y);
      dx=Mix(dx,side+pull,R);
      dy=Mix(dy,armLift,R);
      double headW=S(N+23,N-4,y);
      double hx=side+.53*h-theta*(y-N);
      double hy=(-4.95*h+theta*(x-253))*strength+.32*blink;
      double tail=S(283,329,x)*S(193,141,y);
      double tailTip=S(299,359,x);
      double fan=tailTip*tail;
      hx+=fan*(2.35*flow+hairTime*.8*draft);
      hy+=fan*((h-hair)*4.7+1.1*draft);
      if(s==7){hx=Mix(hx,side+.45*h-theta*(y-N),S(112,84,y));hy=Mix(hy,(-4.95*h+theta*(x-253))*strength,S(112,84,y));}
      dx=Mix(dx,hx,Math.Max(headW,tail));dy=Mix(dy,hy,Math.Max(headW,tail));
      double skirt=(1-L)*S(B+52,B+152,y)*S(450,394,y)*S(28,84,Math.Abs(x-255));
      dx+=skirt*(s==2?.2:1.15)*flow;
      dy-=skirt*(s==2?.2:.86)*drape;
      if(s>=5){
       double vapor=S(83,142,Math.Abs(x-259))*S(400,300,y);
       if(s==8) vapor=S(130,206,Math.Abs(x-254))*S(440,350,y);
       if(s==7)vapor*=S(85,140,y);
       vapor*=1.0-Math.Max(L,R);
       double air=Math.Sin(2*Math.PI*t+y*.019+x*.008);
       dx=Mix(dx,.85*air,vapor);dy=Mix(dy,1.30*flow-.46*air,vapor);
      }
      double boundary=S(0,35,y)*Mix(fixedLegs,S(485,458,y),L*S(161,134,x));
      dx*=boundary;dy*=boundary;
     }
     double X=Math.Clamp(x0-4*dx,1.1,2045.9),Y=Math.Clamp(y0-4*dy,1.1,2045.9);
      double alpha=0,b=0,g=0,r=0;
      for(int iy=-1;iy<=1;iy++){
       double suby=Y+iy*f/3;int v=(int)suby;double fy=suby-v;
       for(int ix=-1;ix<=1;ix++){
        double subx=X+ix*f/3; int u=(int)subx;double fx=subx-u;
        int p=4*(v*W+u);
        double aa=(1-fx)*(1-fy)*a[p+3],ab=fx*(1-fy)*a[p+7],ac=(1-fx)*fy*a[p+8195],ad=fx*fy*a[p+8199];
        alpha+=aa+ab+ac+ad;
        b+=a[p]*aa+a[p+4]*ab+a[p+8192]*ac+a[p+8196]*ad;
        g+=a[p+1]*aa+a[p+5]*ab+a[p+8193]*ac+a[p+8197]*ad;
        r+=a[p+2]*aa+a[p+6]*ab+a[p+8194]*ac+a[p+8198]*ad;
       }
      }
      if(alpha>4.5) {
       int dst=(yy*D+xx)*4;
       dest[dst]=(byte)(b/alpha+.5);dest[dst+1]=(byte)(g/alpha+.5);dest[dst+2]=(byte)(r/alpha+.5);dest[dst+3]=(byte)(alpha/9+.5);
      }
     }
    });
    return dest;
 }

}
'@
$indexes=0..99
$dur=[Diagnostics.Stopwatch]::StartNew()
foreach($n in $levels) {
  $orig=Read-AlphaBitmap (Get-StageSource $n)
  $dir=Join-Path $tmp "stage$n"
  if(!(Test-Path -LiteralPath $dir)){New-Item -ItemType Directory -Path $dir | Out-Null}
  foreach($i in $indexes) {
    $frame=[StageMotion]::Render($orig,$n,$i)
    Write-Frame $frame 768 ("$dir\{0:000}.png" -f $i)
  }
  $same=[System.Linq.Enumerable]::SequenceEqual([StageMotion]::Render($orig,$n,0),[StageMotion]::Render($orig,$n,100))
  "$n loop=$same seconds=$($dur.Elapsed.TotalSeconds)"
  if(!$same){throw 'loop failed'}
  $file="$tmp\hwasan_stage$($n)_idle_00001.webm"
  & $ff -nostdin -n -loglevel error -framerate 25 -i "$dir\%03d.png" -an -c:v libvpx-vp9 -pix_fmt yuva420p -b:v 0 -crf 18 -deadline good -cpu-used 2 -threads 5 -row-mt 1 -auto-alt-ref 0 -g 100 $file
  if($LASTEXITCODE){throw "encode $n failed"}
  "stage $n bytes=$((Get-Item -LiteralPath $file).Length)"
}
```

</details>
