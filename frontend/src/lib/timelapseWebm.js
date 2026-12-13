// A canvas WebP snapshot contains a standalone VP8 keyframe. Store those
// keyframes in WebM at 30 fps without replaying the entire capture in real time.
const encoder = new TextEncoder()
const frameRate = 30

function integer(value) {
  const bytes = []
  do {
    bytes.unshift(value % 256)
    value = Math.floor(value / 256)
  } while (value > 0)
  return new Uint8Array(bytes)
}

function size(value) {
  let width = 1
  while (value >= 2 ** (7 * width) - 1) width++
  const bytes = new Uint8Array(width)
  for (let i = width - 1; i >= 0; i--) {
    bytes[i] = value % 256
    value = Math.floor(value / 256)
  }
  bytes[0] |= 1 << (8 - width)
  return bytes
}

function element(id, ...parts) {
  return new Blob([
    integer(id),
    size(parts.reduce((sum, part) => sum + (part.size ?? part.length), 0)),
    ...parts,
  ])
}

function number(id, value) {
  return element(id, integer(value))
}

function string(id, value) {
  return element(id, encoder.encode(value))
}

export async function vp8Snapshot(webp) {
  if (webp?.type !== 'image/webp') return null
  const bytes = await webp.arrayBuffer()
  const view = new DataView(bytes)
  for (let offset = 12; offset + 8 <= view.byteLength;) {
    const length = view.getUint32(offset + 4, true)
    const start = offset + 8
    if (start + length > view.byteLength) return null
    if (view.getUint32(offset) === 0x56503820) return new Blob([bytes.slice(start, start + length)])
    offset = start + length + (length % 2)
  }
  return null
}

export function timelapseWebm(frames, width, height) {
  const header = element(
    0x1a45dfa3,
    number(0x4286, 1),
    number(0x42f7, 1),
    number(0x42f2, 4),
    number(0x42f3, 8),
    string(0x4282, 'webm'),
    number(0x4287, 2),
    number(0x4285, 2),
  )
  const duration = new DataView(new ArrayBuffer(8))
  duration.setFloat64(0, (frames.length * 1000) / frameRate)
  const info = element(
    0x1549a966,
    number(0x2ad7b1, 1000000),
    string(0x4d80, 'LearningMate'),
    string(0x5741, 'LearningMate'),
    element(0x4489, new Uint8Array(duration.buffer)),
  )
  const tracks = element(
    0x1654ae6b,
    element(
      0xae,
      number(0xd7, 1),
      number(0x73c5, 1),
      number(0x83, 1),
      string(0x86, 'V_VP8'),
      number(0x23e383, Math.round(1e9 / frameRate)),
      element(0xe0, number(0xb0, width), number(0xba, height)),
    ),
  )
  const clusters = []
  const framesPerCluster = frameRate * 5
  for (let first = 0; first < frames.length; first += framesPerCluster) {
    const base = Math.round((first * 1000) / frameRate)
    const blocks = frames.slice(first, first + framesPerCluster).map((frame, index) => {
      const time = Math.round(((first + index) * 1000) / frameRate) - base
      return element(0xa3, new Uint8Array([0x81, time >> 8, time & 255, 0x80]), frame)
    })
    clusters.push(element(0x1f43b675, number(0xe7, base), ...blocks))
  }
  return new Blob([header, element(0x18538067, info, tracks, ...clusters)], { type: 'video/webm' })
}
