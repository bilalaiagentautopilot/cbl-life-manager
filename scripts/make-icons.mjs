import { deflateSync } from 'node:zlib'
import { mkdirSync, writeFileSync } from 'node:fs'

const OUT = new URL('../public/icons/', import.meta.url)
mkdirSync(OUT, { recursive: true })

const TABLE = (() => {
  const table = new Uint32Array(256)
  for (let n = 0; n < 256; n++) {
    let c = n
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1
    table[n] = c >>> 0
  }
  return table
})()

function crc32(buffer) {
  let crc = 0xffffffff
  for (const byte of buffer) crc = TABLE[(crc ^ byte) & 0xff] ^ (crc >>> 8)
  return (crc ^ 0xffffffff) >>> 0
}

function chunk(type, data) {
  const length = Buffer.alloc(4)
  length.writeUInt32BE(data.length, 0)
  const body = Buffer.concat([Buffer.from(type, 'latin1'), data])
  const crc = Buffer.alloc(4)
  crc.writeUInt32BE(crc32(body), 0)
  return Buffer.concat([length, body, crc])
}

function encodePng(size, pixels) {
  const raw = Buffer.alloc(size * (size * 4 + 1))
  for (let y = 0; y < size; y++) {
    raw[y * (size * 4 + 1)] = 0
    pixels.copy(raw, y * (size * 4 + 1) + 1, y * size * 4, (y + 1) * size * 4)
  }
  const ihdr = Buffer.alloc(13)
  ihdr.writeUInt32BE(size, 0)
  ihdr.writeUInt32BE(size, 4)
  ihdr[8] = 8
  ihdr[9] = 6
  ihdr[10] = 0
  ihdr[11] = 0
  ihdr[12] = 0
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', ihdr),
    chunk('IDAT', deflateSync(raw, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ])
}

function distToSegment(px, py, ax, ay, bx, by) {
  const dx = bx - ax
  const dy = by - ay
  const lengthSquared = dx * dx + dy * dy
  const t = Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / lengthSquared))
  const x = ax + t * dx
  const y = ay + t * dy
  return Math.hypot(px - x, py - y)
}

function render(size, { maskable }) {
  const pixels = Buffer.alloc(size * size * 4)
  const scale = maskable ? 0.74 : 1
  const center = size / 2
  const radius = size * 0.25 * scale
  const thickness = size * 0.055 * scale
  const stroke = size * 0.075 * scale
  const check = [
    [center - radius * 0.52, center + radius * 0.02],
    [center - radius * 0.1, center + radius * 0.42],
    [center + radius * 0.58, center - radius * 0.42],
  ]
  const corner = size * 0.225
  const samples = 4

  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      let r = 0
      let g = 0
      let b = 0
      let a = 0
      for (let sy = 0; sy < samples; sy++) {
        for (let sx = 0; sx < samples; sx++) {
          const px = x + (sx + 0.5) / samples
          const py = y + (sy + 0.5) / samples

          // Rounded-square card, unless it is a maskable icon that must be full bleed.
          let inside = true
          if (!maskable) {
            const qx = Math.min(px, size - px)
            const qy = Math.min(py, size - py)
            if (qx < corner && qy < corner) {
              inside = Math.hypot(corner - qx, corner - qy) <= corner
            }
          }
          if (!inside) continue

          const t = (px + py) / (size * 2)
          let cr = Math.round(6 + (18 - 6) * t)
          let cg = Math.round(50 + (81 - 50) * t)
          let cb = Math.round(49 + (76 - 49) * t)

          const dCenter = Math.hypot(px - center, py - center)
          const onRing = Math.abs(dCenter - radius) <= thickness / 2
          const dCheck = Math.min(
            distToSegment(px, py, check[0][0], check[0][1], check[1][0], check[1][1]),
            distToSegment(px, py, check[1][0], check[1][1], check[2][0], check[2][1]),
          )
          const onCheck = dCheck <= stroke / 2

          let alpha = 1
          if (onCheck) {
            cr = 203
            cg = 255
            cb = 84
          } else if (onRing) {
            cr = 203
            cg = 255
            cb = 84
            alpha = 0.55
          }

          r += cr * alpha
          g += cg * alpha
          b += cb * alpha
          a += alpha
        }
      }
      const count = samples * samples
      const offset = (y * size + x) * 4
      if (a === 0) {
        pixels[offset + 3] = 0
      } else {
        pixels[offset] = Math.round(r / a)
        pixels[offset + 1] = Math.round(g / a)
        pixels[offset + 2] = Math.round(b / a)
        pixels[offset + 3] = Math.round((a / count) * 255)
      }
    }
  }
  return encodePng(size, pixels)
}

writeFileSync(new URL('icon-192.png', OUT), render(192, { maskable: false }))
writeFileSync(new URL('icon-512.png', OUT), render(512, { maskable: false }))
writeFileSync(new URL('icon-maskable-512.png', OUT), render(512, { maskable: true }))
console.log('icons written')
