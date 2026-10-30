const { spawnSync } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');

const root = __dirname;

/** Key=value reader for local.properties (signing) and version.properties. */
function props(name) {
  const file = path.join(root, name);
  if (!fs.existsSync(file)) return {};
  const out = {};
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const m = /^\s*([\w.]+)\s*=\s*(.*)$/.exec(line);
    if (m) out[m[1]] = m[2].trim();
  }
  return out;
}

const local = props('local.properties');
const keystore = local.keystorePath;
const keystorePass = process.env.CBL_KEYSTORE_PASSWORD || local.keystorePassword;
const keyPass = process.env.CBL_KEY_PASSWORD || local.keyPassword || keystorePass;

const versionFile = path.join(root, 'version.properties');
const version = props('version.properties');
if (process.argv.includes('--bump')) {
  version.versionCode = String(Number(version.versionCode) + 1);
  fs.writeFileSync(versionFile,
      'versionCode=' + version.versionCode + '\nversionName=' + version.versionName + '\n');
}
const sdk = 'C:\\Users\\Bilal (ShahNoor)\\AppData\\Local\\Android\\Sdk';
const jdkCandidates = ['D:\\cbl-tools\\jdk17', 'C:\\Users\\Bilal (ShahNoor)\\AppData\\Local\\cbl-tools\\jdk17'];
const jdk = jdkCandidates.find((p) => fs.existsSync(path.join(p, 'bin', 'javac.exe')));
if (!jdk) throw new Error('JDK 17 not found. Expected at D:\\cbl-tools\\jdk17');

const buildTools = path.join(sdk, 'build-tools', '35.0.0');
const androidJar = path.join(sdk, 'platforms', 'android-35', 'android.jar');
const src = path.join(root, 'app', 'src', 'main');
const work = path.join(root, 'build', 'work');
const apk = path.join(root, 'CBL-Life-Manager.apk');

const java = path.join(jdk, 'bin', 'java.exe');
const javac = path.join(jdk, 'bin', 'javac.exe');
const jar = path.join(jdk, 'bin', 'jar.exe');
const aapt2 = path.join(buildTools, 'aapt2.exe');
const zipalign = path.join(buildTools, 'zipalign.exe');
const d8Jar = path.join(buildTools, 'lib', 'd8.jar');
const apksignerJar = path.join(buildTools, 'lib', 'apksigner.jar');

function run(exe, args, cwd) {
  console.log('==> ' + path.basename(exe) + ' ' + args.slice(0, 4).join(' '));
  const r = spawnSync(exe, args, { cwd, stdio: 'inherit' });
  if (r.error) throw r.error;
  if (r.status !== 0) throw new Error(path.basename(exe) + ' failed with exit code ' + r.status);
}

function walk(dir) {
  const out = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) out.push(...walk(full));
    else if (entry.name.endsWith('.java')) out.push(full);
  }
  return out;
}

for (const file of [aapt2, zipalign, d8Jar, apksignerJar, androidJar, javac, jar, java]) {
  if (!fs.existsSync(file)) throw new Error('Missing build tool: ' + file);
}
if (!keystore || !keystorePass) {
  throw new Error('No signing config. Copy local.properties.example to local.properties, or set CBL_KEYSTORE_PASSWORD.');
}
if (!fs.existsSync(keystore)) throw new Error('Keystore not found at ' + keystore);
if (!version.versionCode) throw new Error('version.properties is missing versionCode');

fs.rmSync(work, { recursive: true, force: true });
for (const dir of ['gen', 'classes', 'dex']) fs.mkdirSync(path.join(work, dir), { recursive: true });

run(aapt2, ['compile', '--dir', path.join(src, 'res'), '-o', path.join(work, 'compiled.zip')]);

run(aapt2, [
  'link',
  '-o', path.join(work, 'app-unsigned.apk'),
  '-I', androidJar,
  '--manifest', path.join(src, 'AndroidManifest.xml'),
  '--java', path.join(work, 'gen'),
  '--min-sdk-version', '26',
  '--target-sdk-version', '35',
  '--version-code', version.versionCode,
  '--version-name', version.versionName,
  path.join(work, 'compiled.zip'),
]);

const sources = walk(path.join(work, 'gen')).concat(walk(path.join(src, 'java')));
run(javac, ['-source', '8', '-target', '8', '-bootclasspath', androidJar, '-encoding', 'UTF-8',
  '-d', path.join(work, 'classes')].concat(sources));

run(jar, ['cf', path.join(work, 'classes.jar'), '-C', path.join(work, 'classes'), '.']);
run(java, ['-cp', d8Jar, 'com.android.tools.r8.D8', '--release', '--min-api', '26', '--lib', androidJar,
  '--output', path.join(work, 'dex'), path.join(work, 'classes.jar')]);

fs.copyFileSync(path.join(work, 'app-unsigned.apk'), path.join(work, 'app-with-dex.apk'));
run(jar, ['uf', path.join(work, 'app-with-dex.apk'), 'classes.dex'], path.join(work, 'dex'));

run(zipalign, ['-f', '4', path.join(work, 'app-with-dex.apk'), path.join(work, 'app-aligned.apk')]);

run(java, ['-jar', apksignerJar, 'sign', '--ks', keystore,
  '--ks-pass', 'pass:' + keystorePass, '--key-pass', 'pass:' + keyPass,
  '--out', apk, path.join(work, 'app-aligned.apk')]);

run(java, ['-jar', apksignerJar, 'verify', '--print-certs', apk]);

console.log('APK ready: ' + apk);
console.log('Size: ' + (fs.statSync(apk).size / 1024).toFixed(0) + ' KB');
