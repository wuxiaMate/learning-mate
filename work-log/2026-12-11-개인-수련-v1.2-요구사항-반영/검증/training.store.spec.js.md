# training.spec.js

목표 달성 이후 순공과 재개를 유지하고 카메라 연결이 끊기면 순공을 멈추는지 확인한다. [원본 파일](../../../frontend/src/stores/__tests__/training.spec.js)

```javascript
// 추가 또는 수정
    expect(training.currentElapsed()).toBe(11 * MINUTE)
    expect(labels(training.session)).toEqual(['수련 시작', '수동 일시정지', '수련 재개'])
  })

  it('목표 시간을 채운 뒤에도 계속 재고 목표 달성은 한 번 남겨요', () => {
    const training = useTrainingStore()
    training.start({ name: '폐관 수련', subject: '알고리즘', target: MINUTE, environment: {} })
    vi.advanceTimersByTime(MINUTE + 1000)
    expect(training.achieved).toBe(true)
    expect(training.session.started).not.toBeNull()
    expect(training.currentElapsed()).toBe(MINUTE + 1000)
    expect(labels(training.session)).toEqual(['수련 시작', '목표 달성'])
    training.togglePause()
    expect(training.session.started).toBeNull()
  })

  it('수련 중 카메라가 끊기면 기존 순공에서 멈춰요', () => {
    const training = useTrainingStore()
    const track = new EventTarget()
    training.start({ name: '운기 조식', environment: {} })
    training.attachCamera({
      getTracks: () => [],
      getVideoTracks: () => [track],
    })
    vi.advanceTimersByTime(3000)
    track.dispatchEvent(new Event('ended'))
    vi.advanceTimersByTime(6000)
    expect(training.cameraLost).toBe(true)
    expect(training.currentElapsed()).toBe(3000)
    expect(labels(training.session)).toEqual(['수련 시작', '카메라 연결 끊김'])
  })

  it('운기 조식은 목표 없이 계속 재요', () => {
    const training = useTrainingStore()
    training.start({ name: '운기 조식', subject: '자유 수련', target: null, environment: {} })
    vi.advanceTimersByTime(200 * MINUTE)

// ... 기존 구현 생략

// 추가 또는 수정
    expect(yard.navCurrent).toBe('taxonomy')
    expect(yard.navGroup).toBe('training')
  })

  it('목표를 채운 수련도 출관 전까지 계속 이어갈 수 있어요', () => {
    const yard = useYardStore()
    const training = useTrainingStore()
    yard.startSession({ name: '폐관 수련', subject: '알고리즘', target: MINUTE, environment: {} })
    expect(yard.panel.open).toBe(false)
    vi.advanceTimersByTime(2 * MINUTE)
    training.visitYard()
    expect(training.sceneActive).toBe(false)
    expect(yard.resumeSession()).toBe(true)
    expect(training.sceneActive).toBe(true)
    expect(training.paused).toBe(false)
    expect(training.currentElapsed()).toBe(2 * MINUTE)
  })

  it('하던 수련으로 돌아가면 풍경을 띄우고 다시 재요', () => {
    const yard = useYardStore()
```
