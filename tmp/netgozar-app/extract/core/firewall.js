// core/firewall.js — Kill Switch + System Proxy
const cp = require('child_process');
const logger = require('./logger');
const store = require('./store');

let killSwitchActive = false;

function run(cmd, args, timeout = 30000) {
  return new Promise(res => {
    let out = '', err = '', c;
    try { c = cp.spawn(cmd, args, { windowsHide: true, shell: false }); } catch (e) { return res({ code: -1, stdout: '', stderr: e.message }); }
    const t = setTimeout(() => { try { c.kill(); } catch {} }, timeout);
    c.stdout?.on('data', d => out += d); c.stderr?.on('data', d => err += d);
    c.on('close', code => { clearTimeout(t); res({ code, stdout: out, stderr: err }); });
    c.on('error', e => { clearTimeout(t); res({ code: -1, stdout: out, stderr: e.message }); });
  });
}

const ps = (s, t = 40000) => run('powershell.exe', ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-Command', s], t);

const KS_BASE = ['NetGozar-KS-Block', 'NetGozar-KS-Core', 'NetGozar-KS-Loop', 'NetGozar-KS-LAN'];
const KS_LEGACY = ['NetGozar-KillSwitch', 'NetGozar-AllowLocal', 'NetGozar-AllowLocal2', 'NetGozar-DNSTest'];
const ksRules = () => [...KS_BASE, ...store.load().ks.allowedApps.map((_, i) => 'NetGozar-KS-App' + i), ...KS_LEGACY];

async function ksRemove() { for (const n of ksRules()) await run('netsh', ['advfirewall', 'firewall', 'delete', 'rule', `name=${n}`]); }

async function ksEnable() {
  const c = store.load(), o = c.ks;
  await ksRemove();
  const add = (name, extra) => run('netsh', ['advfirewall', 'firewall', 'add', 'rule', `name=${name}`, 'dir=out', 'enable=yes', 'profile=any', ...extra]);
  const icons = require('./icons');
  await add('NetGozar-KS-Core', ['action=allow', `program=${icons.coreExe()}`]);
  await add('NetGozar-KS-Loop', ['action=allow', 'remoteip=127.0.0.0/8']);
  if (o.allowLan && !o.strict) await add('NetGozar-KS-LAN', ['action=allow', 'remoteip=LocalSubnet']);
  for (let i = 0; i < o.allowedApps.length; i++) if (require('fs').existsSync(o.allowedApps[i])) await add('NetGozar-KS-App' + i, ['action=allow', `program=${o.allowedApps[i]}`]);
  const r = await add('NetGozar-KS-Block', ['action=block']);
  if (r.code !== 0) throw new Error(r.stderr || 'Kill Switch فعال نشد.');
  killSwitchActive = true;
  logger.log('warn', 'Kill Switch فعال شد' + (o.strict ? ' (سخت‌گیر)' : '') + '.');
}

async function ksDisable() { await ksRemove(); killSwitchActive = false; }

async function ksApply() {
  const c = store.load();
  if (c.killSwitch) await ksEnable();
  else if (killSwitchActive) { await ksDisable(); logger.log('info', 'Kill Switch غیرفعال شد.'); }
}

const REG = 'HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings';

async function systemProxy(on, port) {
  if (on) {
    await run('reg', ['add', REG, '/v', 'ProxyEnable', '/t', 'REG_DWORD', '/d', '1', '/f']);
    await run('reg', ['add', REG, '/v', 'ProxyServer', '/t', 'REG_SZ', '/d', `127.0.0.1:${port}`, '/f']);
    await run('reg', ['add', REG, '/v', 'ProxyOverride', '/t', 'REG_SZ', '/d', '<local>', '/f']);
  } else {
    await run('reg', ['add', REG, '/v', 'ProxyEnable', '/t', 'REG_DWORD', '/d', '0', '/f']);
  }
  await ps(`$s='[DllImport("wininet.dll")] public static extern bool InternetSetOption(IntPtr h,int o,IntPtr b,int l);'; $t=Add-Type -MemberDefinition $s -Name W -Namespace NG -PassThru; $t::InternetSetOption([IntPtr]::Zero,39,[IntPtr]::Zero,0)|Out-Null; $t::InternetSetOption([IntPtr]::Zero,37,[IntPtr]::Zero,0)|Out-Null`);
}

async function cleanupStaleProxy() {
  const c = store.load();
  const r = await run('reg', ['query', REG, '/v', 'ProxyServer']);
  const e = await run('reg', ['query', REG, '/v', 'ProxyEnable']);
  const m = (r.stdout || '').match(/ProxyServer\s+REG_SZ\s+(\S+)/);
  if (m && /0x1\b/.test(e.stdout || '')) {
    const pm = m[1].match(/127\.0\.0\.1:(\d+)/);
    if (pm && [+c.httpPort, +c.socksPort, 10808, 10809].includes(+pm[1])) {
      await systemProxy(false);
      logger.log('warn', 'پروکسی جا‌مانده پاکسازی شد.');
    }
  }
}

module.exports = { run, ps, ksEnable, ksDisable, ksApply, ksRemove, systemProxy, cleanupStaleProxy, isKsActive: () => killSwitchActive, KS_BASE, KS_LEGACY };