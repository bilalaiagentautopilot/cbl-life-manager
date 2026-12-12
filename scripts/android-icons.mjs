// Converts the Android app's vector drawables into a TypeScript icon table,
// so the PWA draws the exact same 24dp glyphs as the APK.
import { readdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

const SRC = 'CBL Life Manager/app/src/main/res/drawable'
const OUT = 'src/components/androidIcons.ts'

const files = readdirSync(SRC).filter((name) => /^ic_.*\.xml$/.test(name)).sort()
const rows = []

for (const file of files) {
  const xml = readFileSync(join(SRC, file), 'utf8')
  const paths = []
  for (const match of xml.matchAll(/<path\b([\s\S]*?)\/>/g)) {
    const attrs = match[1]
    const d = attrs.match(/android:pathData="([^"]+)"/)
    if (!d) continue
    const evenOdd = /android:fillType="evenOdd"/.test(attrs)
    paths.push({ d: d[1], evenOdd })
  }
  if (!paths.length) continue
  const key = file.replace(/^ic_/, '').replace(/\.xml$/, '')
  rows.push({ key, paths })
}

const body = rows
  .map(({ key, paths }) => {
    const items = paths
      .map(({ d, evenOdd }) => `    { d: ${JSON.stringify(d)}${evenOdd ? ', evenOdd: true' : ''} },`)
      .join('\n')
    return `  ${JSON.stringify(key)}: [\n${items}\n  ],`
  })
  .join('\n')

const ts = `// Generated from the Android app's res/drawable/ic_*.xml — do not hand-edit.
export interface AndroidPath {
  d: string
  evenOdd?: boolean
}

export const androidIcons = {
${body}
} satisfies Record<string, AndroidPath[]>

export type AndroidIconName = keyof typeof androidIcons
`

writeFileSync(OUT, ts)
console.log(`wrote ${OUT} with ${rows.length} icons`)
