# hwasan_output.py

[원본 파일](file:///C:/AI/ComfyUI_windows_portable/ComfyUI/custom_nodes/hwasan_output.py)은 ComfyUI가 커스텀 노드를 불러올 때 기본 출력 경로를 설정한다. 기존 워크플로에서 사용하는 상대 하위 경로를 유지한다.

## 주요 변경

```python
from comfy.cli_args import args
import folder_paths

# 추가 — 실행할 때 직접 지정한 경로가 있으면 우선한다.
if not args.output_directory and not args.base_directory:
    folder_paths.set_output_directory(r"C:\ssafy\hwasanImage")

# 추가 — 경로만 설정하며 새 워크플로 노드는 등록하지 않는다.
NODE_CLASS_MAPPINGS = {}
```

이 파일을 비활성화하고 서버를 다시 시작하면 ComfyUI의 기본 경로 설정으로 돌아간다.
