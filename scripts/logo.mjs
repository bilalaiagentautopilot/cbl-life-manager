// Builds the PWA icon set from the real APK launcher icon, so the installed
// home-screen logo is the same artwork, not a look-alike.
import { readFileSync, writeFileSync } from 'node:fs'
import { deflateSync, inflateSync } from 'node:zlib'

const SRC = 'CBL Life Manager/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png'
const BRAND = [6, 50, 49] // --primary #063231, the adaptive icon background

function crc32(buf) {
  let c = ~0
  for (let i = 0; i < buf.length; i++) {
    c ^= buf[i]
    for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1))
  }
  return ~c >>> 0
}

function chunk(type, data) {
  const head = Buffer.alloc(4)
  head.writeUInt32BE(data.length)
  const body = Buffer.concat([Buffer.from(type, 'ascii'), data])
  const crc = Buffer.alloc(4)
  crc.writeUInt32BE(crc32(body))
  return Buffer.concat([head, body, crc])
}

function decodePng(file) {
  const png = readFileSync(file)
  let offset = 8
  let width = 0
  let height = 0
  let depth = 0
  let colorType = 0
  const idat = []
  while (offset < png.length) {
    const length = png.readUInt32BE(offset)
    const type = png.toString('ascii', offset + 4, offset + 8)
    const data = png.subarray(offset + 8, offset + 8 + length)
    if (type === 'IHDR') {
      width = data.readUInt32BE(0)
      height = data.readUInt32BE(4)
      depth = data[8]
      colorType = data[9]
    } else if (type === 'IDAT') {
      idat.push(data)
    }
    offset += length + 12
  }
  if (depth !== 8 || (colorType !== 6 && colorType !== 2)) {
    throw new Error(`unsupported png: depth ${depth} colour ${colorType}`)
  }
  const channels = colorType === 6 ? 4 : 3
  const raw = inflateSync(Buffer.concat(idat))
  const stride = width * channels
  const out = Buffer.alloc(width * height * 4)
  let previous = Buffer.alloc(stride)
  for (let y = 0; y < height; y++) {
    const filter = raw[y * (stride + 1)]
    const line = Buffer.from(raw.subarray(y * (stride + 1) + 1, (y + 1) * (stride + 1)))
    for (let x = 0; x < stride; x++) {
      const a = x >= channels ? line[x - channels] : 0
      const b = previous[x]
      const c = x >= channels ? previous[x - channels] : 0
      if (filter === 1) line[x] = (line[x] + a) & 0xff
      else if (filter === 2) line[x] = (line[x] + b) & 0xff
      else if (filter === 3) line[x] = (line[x] + ((a + b) >> 1)) & 0xff
      else if (filter === 4) {
        const p = a + b - c
        const pa = Math.abs(p - a)
        const pb = Math.abs(p - b)
        const pc = Math.abs(p - c)
        line[x] = (line[x] + (pa <= pb && pa <= pc ? a : pb <= pc ? b : c)) & 0xff
      }
    }
    for (let x = 0; x < width; x++) {
      const s = x * channels
      const t = (y * width + x) * 4
      out[t] = line[s]
      out[t + 1] = line[s + 1]
      out[t + 2] = line[s + 2]
      out[t + 3] = channels === 4 ? line[s + 3] : 255
    }
    previous = line
  }
  return { width, height, data: out }
}

function encodePng(width, height, rgba) {
  const stride = width * 4
  const raw = Buffer.alloc((stride + 1) * height)
  for (let y = 0; y < height; y++) {
    raw[y * (stride + 1)] = 0
    rgba.copy(raw, y * (stride + 1) + 1, y * stride, (y + 1) * stride)
  }
  const ihdr = Buffer.alloc(13)
  ihdr.writeUInt32BE(width, 0)
  ihdr.writeUInt32BE(height, 4)
  ihdr[8] = 8
  ihdr[9] = 6
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', ihdr),
    chunk('IDAT', deflateSync(raw, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ])
}

function sample(image, x, y) {
  const sx = Math.min(image.width - 1, Math.max(0, x))
  const sy = Math.min(image.height - 1, Math.max(0, y))
  const i = (sy * image.width + sx) * 4
  return [
    image.data[i],
    image.data[i + 1],
    image.data[i + 2],
    image.data[i + 3],
  ]
}

/** Bilinear resize of the launcher art onto a square canvas of `size`. */
function render(image, size, logoScale) {
  const out = Buffer.alloc(size * size * 4)
  const logoSize = size * logoScale
  const origin = (size - logoSize) / 2
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      const t = (y * size + x) * 4
      const inside =
        x >= origin && x < origin + logoSize && y >= origin && y < origin + logoSize
      if (!inside) {
        out[t] = BRAND[0]
        out[t + 1] = BRAND[1]
        out[t + 2] = BRAND[2]
        out[t + 3] = 255
        continue
      }
      const u = ((x - origin) / logoSize) * (image.width - 1)
      const v = ((y - origin) / logoSize) * (image.height - 1)
      const x0 = Math.floor(u)
      const y0 = Math.floor(v)
      const fx = u - x0
      const fy = v - y0
      const p00 = sample(image, x0, y0)
      const p10 = sample(image, x0 + 1, y0)
      const p01 = sample(image, x0, y0 + 1)
      const p11 = sample(image, x0 + 1, y0 + 1)
      for (let c = 0; c < 4; c++) {
        const top = p00[c] * (1 - fx) + p10[c] * fx
        const bottom = p01[c] * (1 - fx) + p11[c] * fx
        out[t + c] = Math.round(top * (1 - fy) + bottom * fy)
      }
    }
  }
  return encodePng(size, size, out)
}

const image = decodePng(SRC)
console.log(`source ${image.width}x${image.height}`)

writeFileSync('public/icons/icon-192.png', render(image, 192, 1))
writeFileSync('public/icons/icon-512.png', render(image, 512, 1))
// Maskable: the logo sits inside the 80% safe zone so Android can crop it.
writeFileSync('public/icons/icon-maskable-512.png', render(image, 512, 0.78))
console.log('wrote public/icons/icon-192.png, icon-512.png, icon-maskable-512.png')
