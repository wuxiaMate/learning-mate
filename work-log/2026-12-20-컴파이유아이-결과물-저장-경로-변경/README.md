# ComfyUI 결과물 저장 경로 변경

앞으로 생성하는 이미지와 영상을 [새 출력 폴더](file:///C:/ssafy/hwasanImage/)에 저장하도록 기본값을 변경했다.

## 작업 내용

1. 기존 기본 경로 `C:\AI\ComfyUI_windows_portable\ComfyUI\output`과 새 경로 `C:\ssafy\hwasanImage`를 확인했다. 기존 결과물은 옮기지 않았다.
2. 현재 서버는 Python으로 직접 실행되고 있어 배치 파일과 직접 실행에 공통으로 적용되는 [출력 경로 설정 파일](출력-설정/hwasan_output.py.md)을 추가했다. ComfyUI 본체, 실행 배치 파일, 워크플로는 그대로 뒀다.
3. 대기열이 빈 상태에서 ComfyUI-Manager로 서버를 재시작했다. 기존의 로컬 주소와 포트는 유지했다.

## 검증 결과

- 내장 Python에서 기본 실행 시 새 폴더가 선택되고 명시적인 출력 경로나 기본 디렉터리 옵션이 있으면 기존 선택이 유지되는 것을 확인했다.
- 실행 중인 서버에서 EmptyImage와 SaveImage로 64×64 PNG를 새 출력 폴더에 저장하고 다시 열었다.
- CreateVideo와 SaveVideo로 16fps, 2프레임 MP4를 [video 하위 폴더](file:///C:/ssafy/hwasanImage/video/)에 저장했다. 기존 화산열공 워크플로의 `video/` 접두사를 그대로 사용할 수 있다.
- 검증용 PNG, MP4와 해당 테스트 작업 기록만 정리했다. 대기열은 0건이고 기존 폴더는 작업 전후 모두 2,205개 파일, 2,742,636,465바이트였다.

커스텀 노드를 비활성화하거나 실행 시 별도 경로를 지정하면 이 기본값이 적용되지 않는다.
