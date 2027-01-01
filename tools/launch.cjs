/**
 * TapeFeeder launcher.
 *
 * Usage:
 *   node tools/launch.cjs                       - open the game (title screen)
 *   node tools/launch.cjs 127.0.0.1:25565       - open the game and join a server
 *   node tools/launch.cjs single "World name"   - open the game and join a singleplayer world
 *
 * Uses the selected account from .minecraft/TlauncherProfiles.json (name + uuid),
 * so singleplayer worlds and offline servers see the same player as in TLauncher.
 * Requires the Fabric profile "fabric-loader-*-1.21.11" to be installed in .minecraft/versions.
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { Client } = require('minecraft-launcher-core');

const ROOT = process.env.MC_DIR || path.join(process.env.APPDATA || '', '.minecraft');
const MC_VERSION = '1.21.11';
const JAR_NAME = 'tapefeeder-1.0.0.jar';

function offlineUuid(name) {
  const md5 = crypto.createHash('md5').update(`OfflinePlayer:${name}`, 'utf8').digest();
  md5[6] = (md5[6] & 0x0f) | 0x30;
  md5[8] = (md5[8] & 0x3f) | 0x80;
  const h = md5.toString('hex');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
}

function readAccount() {
  try {
    const p = JSON.parse(fs.readFileSync(path.join(ROOT, 'TlauncherProfiles.json'), 'utf8'));
    const acc = p.accounts && p.accounts[p.selectedAccountUUID];
    if (acc && acc.username) {
      return { name: acc.username, uuid: acc.uuid || offlineUuid(acc.username) };
    }
  } catch (e) {
    // TLauncher profiles not found / unreadable - fall back to offline account
  }
  return { name: 'Player', uuid: offlineUuid('Player') };
}

function findJava() {
  const candidates = [];
  if (process.env.JAVA_HOME) candidates.push(path.join(process.env.JAVA_HOME, 'bin', 'javaw.exe'));
  candidates.push('C:/Program Files/Eclipse Adoptium/jdk-21.0.3.9-hotspot/bin/javaw.exe');
  for (const base of ['C:/Program Files/Eclipse Adoptium', 'C:/Program Files/Java', 'C:/Program Files/Microsoft']) {
    try {
      for (const d of fs.readdirSync(base)) {
        if (/jdk|jre/i.test(d)) candidates.push(path.join(base, d, 'bin', 'javaw.exe'));
      }
    } catch (e) {}
  }
  for (const runtime of [path.join(ROOT, 'runtime'), path.join(ROOT, 'jre')]) {
    try {
      for (const d of fs.readdirSync(runtime)) {
        candidates.push(path.join(runtime, d, 'bin', 'javaw.exe'));
        for (const os of ['windows', 'windows-x64']) {
          candidates.push(path.join(runtime, d, os, d, 'bin', 'javaw.exe'));
        }
      }
    } catch (e) {}
  }
  return candidates.find(p => { try { return fs.existsSync(p); } catch (e) { return false; } });
}

function findFabricProfile() {
  const versions = path.join(ROOT, 'versions');
  let list = [];
  try {
    list = fs.readdirSync(versions)
      .filter(d => d.startsWith('fabric-loader') && d.includes(MC_VERSION))
      .sort();
  } catch (e) {}
  return list[list.length - 1] || null;
}

async function main() {
  const version = findFabricProfile();
  if (!version) {
    console.error(`Не найден профиль Fabric для Minecraft ${MC_VERSION} в ${path.join(ROOT, 'versions')}.`);
    console.error('Установи Fabric 1.21.11 через TLauncher и запусти ещё раз.');
    process.exit(1);
  }
  const modJar = path.join(ROOT, 'mods', JAR_NAME);
  if (!fs.existsSync(modJar)) {
    console.error(`Не найден мод: ${modJar}`);
    console.error('Скопируй tapefeeder-1.0.0.jar в папку mods (или запусти start.bat из папки проекта).');
    process.exit(1);
  }
  const java = findJava();
  if (!java) {
    console.error('Не найден javaw.exe (нужна Java 21). Установи JDK 21 или задай JAVA_HOME.');
    process.exit(1);
  }

  const account = readAccount();
  const args = process.argv.slice(2);
  const dryRun = args.includes('--dry-run');
  let quickPlay;
  if (args[0] === 'single' && args[1]) {
    quickPlay = { type: 'singleplayer', identifier: args[1] };
  } else if (args[0] && !args[0].startsWith('-')) {
    quickPlay = { type: 'multiplayer', identifier: args[0] };
  }

  console.log(`[TapeFeeder] Профиль: ${version}`);
  console.log(`[TapeFeeder] Аккаунт: ${account.name}`);
  console.log(`[TapeFeeder] Java: ${java}`);
  console.log(quickPlay ? `[TapeFeeder] Автовход: ${quickPlay.type} ${quickPlay.identifier}` : '[TapeFeeder] Запуск на главное меню');
  if (dryRun) {
    console.log('[TapeFeeder] --dry-run: проверка прошла, игру не запускаю.');
    return;
  }

  const launcher = new Client();
  const options = {
    authorization: {
      access_token: '0',
      client_token: '0',
      uuid: account.uuid,
      name: account.name,
      user_properties: '{}',
      meta: { type: 'msa', demo: false },
    },
    root: ROOT,
    version: { number: MC_VERSION, type: 'release', custom: version },
    memory: { max: process.env.MC_MEMORY || '4G', min: '1G' },
    javaPath: java,
    window: { width: 1280, height: 720 },
  };
  if (quickPlay) options.quickPlay = quickPlay;

  const proc = await launcher.launch(options);
  launcher.on('debug', e => {
    const s = String(e);
    if (/error|fail/i.test(s)) console.log('[debug] ' + s);
  });
  launcher.on('data', e => {
    const s = String(e);
    if (/TapeFeeder|ERROR|FATAL|Exception|Stopping/i.test(s)) process.stdout.write(s);
  });
  proc.on('close', code => process.exit(code == null ? 0 : code));
}

main().catch(e => {
  console.error('[TapeFeeder] Ошибка запуска:', e && e.message ? e.message : e);
  process.exit(1);
});
