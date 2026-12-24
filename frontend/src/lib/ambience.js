// 수련 중 배경음(빗소리, 바람 소리)을 백색 소음으로 만들어 들려줘요.
// 멈출 때 부를 함수를 돌려주고, 소리가 없으면 아무것도 돌려주지 않아요.
export function playTrainingAmbience(sound, volume) {
  if (!sound || sound === '없음' || !volume || !window.AudioContext) return undefined
  const audio = new AudioContext()
  const wind = sound === '바람 소리'
  const buffer = audio.createBuffer(1, audio.sampleRate * 3, audio.sampleRate)
  const samples = buffer.getChannelData(0)
  for (let index = 0; index < samples.length; index++) samples[index] = Math.random() * 2 - 1
  const noise = audio.createBufferSource()
  noise.buffer = buffer
  noise.loop = true
  const filter = audio.createBiquadFilter()
  filter.type = 'lowpass'
  filter.frequency.value = wind ? 330 : 2400
  const gain = audio.createGain()
  gain.gain.value = (volume / 100) * (wind ? 0.68 : 0.22)
  noise.connect(filter).connect(gain).connect(audio.destination)
  noise.start()
  audio.resume().catch(() => {})
  return () => audio.close().catch(() => {})
}
