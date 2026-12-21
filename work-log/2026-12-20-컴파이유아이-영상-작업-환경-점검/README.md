# ComfyUI 영상 작업 환경 점검

화산열공 캐릭터 후속 작업에 앞서 로컬 ComfyUI의 설치 상태와 기존 워크플로가 요구하는 파일을 확인했다.

## 확인 순서와 결과

1. [설치 폴더](file:///C:/AI/ComfyUI_windows_portable/)와 [실행 배치 파일](file:///C:/AI/ComfyUI_windows_portable/run_nvidia_gpu.bat)을 읽었다. Windows 포터블 버전이 내장 Python으로 실행 중이며 로컬 주소는 [ComfyUI](http://127.0.0.1:8188/)다.
2. 실행 프로세스, 수신 포트, GPU 정보와 로컬 API의 `/system_stats`, `/queue`를 조회했다. ComfyUI 0.49.0, Python 3.13.14, PyTorch 2.14.1+cu130 환경이다. RTX 4060 Ti 8GB가 CUDA 장치로 인식됐고 점검 시 실행 및 대기 작업은 각각 0건이었다.
3. [기존 워크플로](file:///C:/AI/ComfyUI_windows_portable/ComfyUI/user/default/workflows/화산열공_베기_제자리복귀.json)와 C:/AI에 있는 같은 이름의 파일은 SHA-256이 일치했다. 17개 노드의 12종 유형 모두 `/object_info`에서 조회됐다. Wan2.2 I2V A14B 고노이즈·저노이즈 GGUF 모델, LightX2V 4단계 LoRA 2개, UMT5 인코더, Wan 2.1 VAE와 입력 이미지가 각 노드의 선택 목록에 있었다.
4. 워크플로 연결과 설정값을 확인했다. 시작과 끝에 같은 이미지가 연결돼 있으며 624×624, 65프레임, 초당 16프레임 설정이다. ComfyUI 출력 폴더에서 기존 1단계 MP4 4개를 확인했다.
5. [입력 이미지](file:///C:/AI/ComfyUI_windows_portable/ComfyUI/input/hwasan_stage1.png)의 SHA-256은 바탕화면의 1단계 원본과 일치했다. 우측 하단 마크를 제거한 [투명본](<file:///C:/Users/Unpack/Desktop/화산파 캐릭터/화산열공 1단계 캐릭터-투명.png>)은 아직 연결되지 않았다.

## 변경 파일과 점검 범위

이 README.md만 추가했다. ComfyUI 설정, 모델, 입력 이미지, 워크플로와 기존 결과물은 변경하지 않았다. 새 생성 요청을 보내지 않아 실제 렌더링 성공 여부와 소요 시간은 이번 점검에서 측정하지 않았다.
