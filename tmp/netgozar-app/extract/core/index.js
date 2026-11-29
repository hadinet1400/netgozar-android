const brand = require('./brand');
// core/index.js â€” Export + IPC Wiring ع©ط§ظ…ظ„
const path = require('path');
const fs = require('fs');
const os = require('os');
const { app, shell, dialog, safeStorage } = require('electron');
const { pathToFileURL } = require('url');

const logger = require('./logger');
const store = require('./store');
const icons = require('./icons');
const firewall = require('./firewall');
const dns = require('./dns');
const network = require('./network');
const rules = require('./rules');
const gaming = require('./gaming');
const xray = require('./xray');
const subscriptions = require('./subscriptions');
const doctor = require('./doctor');
const update = require('./update');
const license = require('./license');
const cloudsub = require('./cloudsub');

function registerIpc(ipcMain, win) {
  logger.setWindow(win);
  store.setWindow(win);
  const send = logger.send;

  /* ================= CONFIG ================= */
  ipcMain.handle('config:get', () => store.load());
  ipcMain.handle('config:save', async (_, c) => {
    const prev = store.load();
    store.save(c);
    if (!!c.killSwitch !== !!prev.killSwitch || JSON.stringify(c.ks) !== JSON.stringify(prev.ks)) {
      await firewall.ksApply().catch(e => logger.log('warn', e.message));
    }
    if (xray.isConnected()) {
      if (c.systemProxy) await firewall.systemProxy(true, c.httpPort).catch(() => {});
      else await firewall.systemProxy(false).catch(() => {});
    }
    if (JSON.stringify(c.watchdog) !== JSON.stringify(prev.watchdog)) {
      xray.stopWatchdog();
      if (xray.isConnected()) xray.startWatchdog(send);
    }
    if (xray.isConnected() && (
      c.routingMode !== prev.routingMode ||
      JSON.stringify(c.rules) !== JSON.stringify(prev.rules) ||
      JSON.stringify(c.presets) !== JSON.stringify(prev.presets) ||
      JSON.stringify(c.secureDns) !== JSON.stringify(prev.secureDns) ||
      JSON.stringify(c.gameMode) !== JSON.stringify(prev.gameMode)
    )) logger.log('warn', 'ط¨ط±ط§غŒ ط§ط¹ظ…ط§ظ„ ظ‚ظˆط§ط¹ط¯/DNS ط¬ط¯غŒط¯طŒ ط¯ظˆط¨ط§ط±ظ‡ ظˆطµظ„ ط´ظˆ.');
    return true;
  });
  ipcMain.handle('backup:export', () => store.backupExport(win));
  ipcMain.handle('backup:import', async () => {
    const c = await store.backupImport(win);
    if (c) send('config:changed', c);
    return c;
  });
  ipcMain.handle('config:exportXray', async () => {
    const c = store.load();
    const s = c.servers.find(x => x.id === c.activeServerId) || c.servers[0];
    if (!s) throw new Error('ط³ط±ظˆط±غŒ ظ†غŒط³طھ.');
    const r = await dialog.showSaveDialog(win, {
      title: 'ط®ط±ظˆط¬غŒ ع©ط§ظ†ظپغŒع¯ Xray', defaultPath: 'xray-config.json',
      filters: [{ name: 'JSON', extensions: ['json'] }]
    });
    if (r.canceled || !r.filePath) return null;
    fs.writeFileSync(r.filePath, JSON.stringify(xray.buildConfig(s, c, { apiPort: c.apiPort }), null, 2));
    return r.filePath;
  });

  /* ================= DNS ================= */
  ipcMain.handle('dns:set', async (_, p) => {
    const c = store.load();
    const primary = dns.normIp(p.primary), secondary = dns.normIp(p.secondary);
    await dns.setDns(primary, secondary, c.selectedAdapter);
    c.dns = { ...p, primary, secondary };
    store.save(c);
    logger.log('success', 'DNS ط§ط¹ظ…ط§ظ„ ط´ط¯: ' + primary);
    return true;
  });
  ipcMain.handle('dns:reset', async () => {
    const c = store.load();
    await dns.resetDns(c.selectedAdapter);
    c.dns = store.defaults().dns;
    store.save(c);
    logger.log('success', 'DNS ظ¾غŒط´â€Œظپط±ط¶ ط´ط¯.');
    return true;
  });
  ipcMain.handle('dns:flush', async () => { await dns.flushDns(); logger.log('success', 'ع©ط´ DNS ظ¾ط§ع© ط´ط¯.'); return true; });
  ipcMain.handle('dns:test', (_, p) => dns.testDnsLatency(p));
  ipcMain.handle('dns:testAll', () => dns.testAllDns(send));
  ipcMain.handle('net:adapters', async () => {
    const r = await firewall.ps(`Get-NetAdapter | Where-Object { $_.Status -eq 'Up' } | Select-Object Name, InterfaceDescription, LinkSpeed | ConvertTo-Json -Compress`);
    try { const j = JSON.parse(r.stdout || '[]'); return Array.isArray(j) ? j : [j]; } catch { return []; }
  });

  /* ================= CORE / ICONS ================= */
  ipcMain.handle('core:ensure', async () => {
    const cur = icons.coreExe();
    if (icons.realExe(cur)) { const v = await icons.verifyCore(cur); if (v.ok) return true; }
    const cands = icons.coreCandidates();
    for (const p of cands.sort((a, b) => icons.scoreCore(b) - icons.scoreCore(a))) {
      const v = await icons.verifyCore(p);
      if (v.ok) { await icons.setCorePath(p, true); logger.log('success', 'ظ‡ط³طھظ‡ ظ¾غŒط¯ط§ ط´ط¯: ' + p); return true; }
    }
    logger.log('warn', 'ظ‡ط³طھظ‡ ظ¾غŒط¯ط§ ظ†ط´ط¯ â€” ط¬ط³طھط¬ظˆغŒ ط®ظˆط¯ع©ط§ط± غŒط§ ط§ظ†طھط®ط§ط¨ ط¯ط³طھغŒ ظ„ط§ط²ظ… ط§ط³طھ.');
    return false;
  });
  ipcMain.handle('core:version', async () => {
    const p = icons.coreExe();
    if (!icons.realExe(p)) return null;
    const v = await icons.verifyCore(p);
    return v.ok ? v.version : null;
  });
  ipcMain.handle('core:pick', async () => {
    const r = await dialog.showOpenDialog(win, {
      title: 'ط§ظ†طھط®ط§ط¨ ظپط§غŒظ„ xray.exe',
      defaultPath: icons.realExe(icons.coreExe()) ? path.dirname(icons.coreExe()) : path.dirname(process.execPath),
      properties: ['openFile'],
      filters: [{ name: 'Xray Core', extensions: ['exe'] }, { name: 'ظ‡ظ…ظ‡ ظپط§غŒظ„â€Œظ‡ط§', extensions: ['*'] }]
    });
    if (r.canceled || !r.filePaths[0]) return null;
    const res = await icons.setCorePath(r.filePaths[0]);
    send('connection:changed', xray.getStatus());
    return res;
  });
  ipcMain.handle('core:setPath', async (_, p) => {
    const res = await icons.setCorePath(p);
    send('connection:changed', xray.getStatus());
    return res;
  });
  ipcMain.handle('core:search', () => icons.searchCore(send));
  ipcMain.handle('core:searchCancel', () => { icons.coreSearchCancel(); return true; });
  ipcMain.handle('core:openFolder', () => {
    const d = icons.coreDir();
    fs.mkdirSync(d, { recursive: true });
    shell.openPath(d);
    return d;
  });
  ipcMain.handle('core:info', async () => {
    const p = icons.coreExe(), ok = icons.realExe(p);
    const v = ok ? await icons.verifyCore(p) : { ok: false, reason: 'ظ¾غŒط¯ط§ ظ†ط´ط¯' };
    return {
      path: p, exists: ok, valid: v.ok, version: v.ok ? v.version : null,
      reason: v.ok ? null : v.reason,
      assets: ok ? icons.coreAssets(path.dirname(p)) : [],
      inAsar: icons.inAsar(p), results: icons.lastResults ? icons.lastResults() : []
    };
  });

  /* ================= XRAY / CONNECTION ================= */
  ipcMain.handle('xray:connect', (_, s) => xray.startXray(s, send));
  ipcMain.handle('xray:disconnect', async () => { await xray.stopXray(send); return true; });
  ipcMain.handle('xray:status', () => xray.getStatus());
  ipcMain.handle('xray:connectBest', (_, ex) => xray.connectBest(ex || [], send));
  ipcMain.handle('server:parse', (_, l) => subscriptions.parseLink(l));
  ipcMain.handle('server:ping', (_, s) => network.tcpPing(s.address, s.port));

  /* ================= SPEED ================= */
  ipcMain.handle('speed:test', () => xray.speedTestThroughTunnel());
  ipcMain.handle('speed:server', (_, s) => xray.speedTestServer(s, { upload: true }));
  ipcMain.handle('speed:all', (_, ids) => xray.speedTestAll(ids, send));
  ipcMain.handle('speed:cancelAll', () => xray.cancelSpeedAll());

  /* ================= STATS / IP ================= */
  ipcMain.handle('stats:get', () => xray.getLiveStats());
  ipcMain.handle('stats:usage', () => xray.getUsage());
  ipcMain.handle('ip:info', (_, via) => network.getIPInfo(!!via));

  /* ================= SUBSCRIPTIONS ================= */
  ipcMain.handle('subscription:fetch', (_, u) => subscriptions.fetchSubscriptionLinks(u));
  ipcMain.handle('subs:info', async (_, u) => {
    const r = await subscriptions.fetchSubFull(u);
    return { count: r.links.length, info: r.info, title: r.title };
  });
  ipcMain.handle('subs:update', async (_, id) => {
    if (id === cloudsub.CLOUD_ID) return cloudsub.sync(send);
    const r = await subscriptions.updateSubscription(id);
    send('config:changed', store.load());
    return r;
  });
  ipcMain.handle('subs:updateAll', async () => {
    await subscriptions.updateAllSubs(true);
    if (license.hasSerial()) { try { await cloudsub.sync(send); } catch (e) { logger.log('warn', 'ط§ط¨ط±: ' + e.message); } }
    send('config:changed', store.load());
    return true;
  });

  /* ================= LICENSE / SERIAL ================= */
  ipcMain.handle('license:activate', async (_, s) => {
    const r = await license.activate(s);
    try { await cloudsub.sync(send); } catch (e) { logger.log('warn', 'ظ‡ظ…ع¯ط§ظ…â€Œط³ط§ط²غŒ ط§ط¨ط±غŒ: ' + e.message); }
    return r;
  });
  ipcMain.handle('license:deactivate', async () => {
    if (xray.isConnected()) await xray.stopXray(send).catch(() => {});
    cloudsub.removeCloud();
    return license.deactivate();
  });
  ipcMain.handle('license:status', (_, force) => license.getStatus(!!force));
  ipcMain.handle('license:machineId', () => license.getMachineId());
  ipcMain.handle('license:subUrl', () => license.subUrl());
  ipcMain.handle('license:openBot', () => {
    const bot = String(store.load().botUsername || 'netgozar_bot').replace(/^@/, '');
    return shell.openExternal('https://ble.ir/' + bot);
  });
  ipcMain.handle('cloud:sync', () => cloudsub.sync(send));
  ipcMain.handle('cloud:remove', () => cloudsub.removeCloud());

  /* ================= RULES ================= */
  ipcMain.handle('rules:import', async () => {
    const r = await rules.importRulesJSON(win);
    if (r) send('config:changed', store.load());
    return r;
  });
  ipcMain.handle('rules:export', () => rules.exportRulesJSON(win));

  /* ================= GAMING ================= */
  ipcMain.handle('gaming:list', () => Object.keys(gaming.GAME_SERVERS).map(k => ({
    key: k, name: (gaming.GAME_SERVERS[k][0] || {}).name || k
  })));
  ipcMain.handle('gaming:activate', (_, profile) => {
    const c = gaming.activateGameMode(profile);
    send('config:changed', c);
    return c;
  });
  ipcMain.handle('gaming:deactivate', () => {
    const c = gaming.deactivateGameMode();
    gaming.stopPingMonitor();
    send('config:changed', c);
    return c;
  });
  ipcMain.handle('gaming:pingTest', (_, gameKey) => {
    const srv = (gaming.GAME_SERVERS[gameKey] || [])[0];
    if (!srv) throw new Error('ط¨ط§ط²غŒ ظ†ط§ط´ظ†ط§ط®طھظ‡: ' + gameKey);
    return gaming.pingGameServer(srv.host, srv.port, 5);
  });
  ipcMain.handle('gaming:startMonitor', (_, gameKey) => { gaming.startPingMonitor(gameKey, send); return true; });
  ipcMain.handle('gaming:stopMonitor', () => { gaming.stopPingMonitor(); return true; });

  /* ================= DOCTOR ================= */
  ipcMain.handle('doctor:run', () => doctor.runDiagnostics(xray.isConnected(), xray.verifyTunnel));
  ipcMain.handle('doctor:fix', async (_, id) => {
    const r = await doctor.fixIssue(id, xray);
    send('config:changed', store.load());
    return r;
  });

  /* ================= UPDATE ================= */
  ipcMain.handle('update:check', () => update.checkUpdate(send, false));
  ipcMain.handle('update:state', () => update.getState());
  ipcMain.handle('update:download', () => update.downloadUpdate(send, false));
  ipcMain.handle('update:install', () => update.installUpdate());
  ipcMain.handle('update:cancel', () => { update.cancelDownload(); return true; });
  ipcMain.handle('update:skip', () => { update.skipVersion(send); return true; });
  ipcMain.handle('update:openFolder', () => { update.openFolder(); return true; });

  /* ================= FIREWALL ================= */
  ipcMain.handle('killswitch:enable', async () => { await firewall.ksEnable(); return true; });
  ipcMain.handle('killswitch:disable', async () => { await firewall.ksDisable(); return true; });

  /* ================= LOGS ================= */
  ipcMain.handle('logs:get', () => logger.getLogs());

  /* ================= APP INFO / SUPPORT ================= */
  ipcMain.handle('app:info', async () => {
    const c = store.load();
    const logo = icons.iconFile('logo.png') || icons.iconFile('icon.png');
    const cp = icons.coreExe();
    const cv = icons.realExe(cp) ? await icons.verifyCore(cp) : { ok: false };
    return {
      name: 'NetGozar', version: update.APP_VERSION,
      electron: process.versions.electron, chrome: process.versions.chrome, node: process.versions.node,
      arch: process.arch, windows: os.release(),
      corePath: cp, coreExists: icons.realExe(cp), coreVersion: cv.ok ? cv.version : null,
      logoUrl: logo ? pathToFileURL(logo).href : null,
      userData: store.UD(), portable: update.IS_PORTABLE,
      encrypted: (() => { try { return safeStorage.isEncryptionAvailable() && fs.existsSync(store.CFG_ENC()); } catch { return false; } })(),
      links: c.links, botUsername: c.botUsername,
      machineId: license.getMachineId(),
      license: await license.getStatus()
    };
  });
  ipcMain.handle('app:openExternal', (_, u) => {
    const s = String(u || '').trim();
    if (!/^(https?:|mailto:|tg:)/i.test(s)) throw new Error('ظ„غŒظ†ع© ظ…ط¬ط§ط² ظ†غŒط³طھ.');
    return shell.openExternal(s);
  });
  ipcMain.handle('app:openDataFolder', () => shell.openPath(store.UD()));
  ipcMain.handle('app:pickExe', async () => {
    const r = await dialog.showOpenDialog(win, {
      title: 'ط§ظ†طھط®ط§ط¨ ط¨ط±ظ†ط§ظ…ظ‡', properties: ['openFile'],
      filters: [{ name: 'Executable', extensions: ['exe'] }]
    });
    return r.canceled ? null : r.filePaths[0];
  });
  ipcMain.handle('support:diagnostics', async () => {
    const c = store.load();
    const st = await license.getStatus();
    const rows = await doctor.runDiagnostics(xray.isConnected(), xray.verifyTunnel);
    return {
      app: 'NetGozar ' + update.APP_VERSION,
      electron: process.versions.electron,
      windows: `${os.type()} ${os.release()} (${process.arch})`,
      portable: update.IS_PORTABLE,
      core: icons.coreExe(),
      connected: xray.isConnected(),
      server: xray.getConnectedServer()?.name || 'â€”',
      ports: `SOCKS ${c.socksPort} / HTTP ${c.httpPort} / API ${c.apiPort}`,
      routing: c.routingMode,
      secureDns: c.secureDns.enabled ? c.secureDns.provider : 'off',
      killSwitch: !!c.killSwitch,
      gameMode: c.gameMode?.enabled ? (c.gameMode.game || 'on') : 'off',
      serial: st.serial || 'â€”',
      licenseActive: !!st.active,
      trafficUsed: st.used || 0, trafficTotal: st.total || 0,
      machineId: license.getMachineId(),
      servers: c.servers.length, subs: (c.subscriptions || []).length,
      checks: rows.map(r => `${r.title}: ${r.status} â€” ${r.detail || ''}`),
      logs: logger.getLogs().slice(-30).map(l => `[${l.time}] ${l.level}: ${l.message}`)
    };
  });
  ipcMain.handle('support:saveLogs', async () => {
    const d = await (async () => {
      const c = store.load();
      return { app: 'NetGozar ' + update.APP_VERSION, core: icons.coreExe(), connected: xray.isConnected(), serial: c.license?.serial || 'â€”' };
    })();
    const dir = path.join(store.UD(), 'logs');
    fs.mkdirSync(dir, { recursive: true });
    const file = path.join(dir, `netgozar-${new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-')}.log`);
    const head = Object.entries(d).map(([k, v]) => `${k}: ${v}`).join('\n');
    fs.writeFileSync(file, `NetGozar diagnostics\n====================\n${head}\n\nLOGS\n====\n` +
      logger.getLogs().map(l => `[${l.time}] ${l.level}: ${l.message}`).join('\n') + '\n', 'utf8');
    shell.showItemInFolder(file);
    return file;
  });

  /* ================= LICENSE ENFORCEMENT ================= */
  license.onExhausted(async () => {
    logger.log('error', 'ط­ط¬ظ… طھظ…ط§ظ… ط´ط¯ â€” ظ‚ط·ط¹ ط§طھطµط§ظ„.');
    try { await xray.stopXray(send); } catch {}
    send('license:changed', await license.getStatus(true));
  });
}

/* ط´ط±ظˆط¹ طھط§غŒظ…ط± ط§ط´طھط±ط§ع©â€Œظ‡ط§ */
// // subscriptions.startSubTimer();

module.exports = {
  brand,
  registerIpc,
  logger, store, icons, firewall, dns, network, rules,
  gaming, xray, subscriptions, doctor, update, license, cloudsub
};

