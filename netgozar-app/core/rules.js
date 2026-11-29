// core/rules.js — قوانین مسیریابی + JSON import/export
const fs = require('fs');
const { dialog } = require('electron');
const logger = require('./logger');
const store = require('./store');

const PRESETS = {
  telegram: { domain: ['domain:telegram.org', 'domain:t.me', 'domain:telegra.ph', 'domain:telesco.pe', 'domain:tdesktop.com'], ip: ['91.108.4.0/22', '91.108.8.0/22', '91.108.12.0/22', '91.108.16.0/22', '91.108.20.0/22', '149.154.160.0/20'] },
  youtube: { domain: ['domain:youtube.com', 'domain:youtu.be', 'domain:googlevideo.com', 'domain:ytimg.com', 'domain:youtube-nocookie.com'] },
  instagram: { domain: ['domain:instagram.com', 'domain:cdninstagram.com', 'domain:facebook.com', 'domain:fbcdn.net', 'domain:fb.com'] },
  gaming: { domain: ['domain:steampowered.com', 'domain:steamcommunity.com', 'domain:steamstatic.com', 'domain:epicgames.com', 'domain:riotgames.com', 'domain:playvalorant.com', 'domain:ea.com', 'domain:battle.net', 'domain:blizzard.com', 'domain:playstation.net', 'domain:xboxlive.com'] },
  ads: { domain: ['domain:doubleclick.net', 'domain:googleadservices.com', 'domain:googlesyndication.com', 'domain:adservice.google.com', 'domain:taboola.com', 'domain:outbrain.com', 'domain:yektanet.com', 'domain:mediaad.org', 'domain:najva.com', 'domain:tavoos.net'] }
};

const GAME_PRESETS = {
  pubg: { domain: ['domain:pubg.com', 'domain:pubgmobile.com', 'domain:krafton.com'], ip: [] },
  cod: { domain: ['domain:callofduty.com', 'domain:activision.com', 'domain:demonware.net'], ip: [] },
  valorant: { domain: ['domain:playvalorant.com', 'domain:riotgames.com', 'domain:rgl.gg'], ip: [] },
  cs2: { domain: ['domain:counter-strike.net', 'domain:valvesoftware.com', 'domain:steamcommunity.com'], ip: [] },
  fortnite: { domain: ['domain:fortnite.com', 'domain:epicgames.com', 'domain:unrealengine.com'], ip: [] },
  dota2: { domain: ['domain:dota2.com', 'domain:valvesoftware.com', 'domain:steamcommunity.com'], ip: [] },
  lol: { domain: ['domain:leagueoflegends.com', 'domain:riotgames.com', 'domain:rgl.gg'], ip: [] },
  apex: { domain: ['domain:ea.com', 'domain:origin.com', 'domain:easports.com'], ip: [] }
};

function splitRules(lines) {
  const domain = [], ip = [];
  for (const raw of (lines || [])) {
    const v = String(raw).trim();
    if (!v || v.startsWith('#')) continue;
    if (/^\d{1,3}(\.\d{1,3}){3}(\/\d{1,2})?$/.test(v) || v.startsWith('geoip:')) ip.push(v);
    else domain.push(v.includes(':') ? v : 'domain:' + v);
  }
  return { domain, ip };
}

function validateRule(line) {
  const v = String(line).trim();
  if (!v || v.startsWith('#')) return { valid: true, skip: true };
  if (/^\d{1,3}(\.\d{1,3}){3}(\/\d{1,2})?$/.test(v)) return { valid: true, type: 'ip' };
  if (/^(domain|full|regexp|geosite|geoip):/.test(v)) return { valid: true, type: 'domain' };
  if (/^[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/.test(v)) return { valid: true, type: 'domain', normalized: 'domain:' + v };
  return { valid: false, error: `قانون نامعتبر: ${v}` };
}

async function importRulesJSON(win) {
  const r = await dialog.showOpenDialog(win, { title: 'وارد کردن قوانین مسیریابی', properties: ['openFile'], filters: [{ name: 'JSON', extensions: ['json'] }] });
  if (r.canceled || !r.filePaths[0]) return null;
  try {
    const data = JSON.parse(fs.readFileSync(r.filePaths[0], 'utf8'));
    const rules = data.rules || data;
    if (!rules.proxy && !rules.direct && !rules.block) throw new Error('فرمت فایل نامعتبر است.');
    const c = store.load();
    const merge = (existing, incoming) => [...new Set([...existing, ...(incoming || [])])];
    c.rules.direct = merge(c.rules.direct, rules.direct);
    c.rules.proxy = merge(c.rules.proxy, rules.proxy);
    c.rules.block = merge(c.rules.block, rules.block);
    store.save(c);
    const total = (rules.direct?.length || 0) + (rules.proxy?.length || 0) + (rules.block?.length || 0);
    logger.log('success', `${total} قانون مسیریابی وارد شد.`);
    return { imported: total, name: data.name || 'واردشده' };
  } catch (e) { throw new Error('خطا در وارد کردن: ' + e.message); }
}

async function exportRulesJSON(win) {
  const c = store.load();
  const r = await dialog.showSaveDialog(win, { title: 'خروجی قوانین مسیریابی', defaultPath: 'netgozar-rules.json', filters: [{ name: 'JSON', extensions: ['json'] }] });
  if (r.canceled || !r.filePath) return null;
  const data = { name: 'NetGozar Custom Rules', version: '1.0', exportedAt: new Date().toISOString(), rules: c.rules };
  fs.writeFileSync(r.filePath, JSON.stringify(data, null, 2), 'utf8');
  logger.log('success', 'قوانین مسیریابی صادر شد.');
  return r.filePath;
}

module.exports = { PRESETS, GAME_PRESETS, splitRules, validateRule, importRulesJSON, exportRulesJSON };