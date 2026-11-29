// core/logger.js — لاگ مرکزی + ارسال رویداد + اعلان ویندوز
const logBuffer = [];
let winRef = null;
let statusHook = null;

function setWindow(w) { winRef = w; }
function getWindow() { return winRef; }

function send(channel, data) {
  try {
    if (winRef && !winRef.isDestroyed() && winRef.webContents && !winRef.webContents.isDestroyed()) {
      winRef.webContents.send(channel, data);
    }
  } catch {}
}

function log(level, message) {
  const lv = ['info', 'success', 'warn', 'error'].includes(level) ? level : 'info';
  const entry = { time: new Date().toISOString(), level: lv, message: String(message == null ? '' : message) };
  logBuffer.unshift(entry);
  if (logBuffer.length > 1000) logBuffer.length = 1000;
  send('app:log', entry);
  try {
    const tag = lv === 'error' ? 'ERR' : lv === 'warn' ? 'WRN' : lv === 'success' ? 'OK ' : 'INF';
    process.stdout.write(`[NG ${tag}] ${entry.message}\n`);
  } catch {}
  return entry;
}

const info = m => log('info', m);
const success = m => log('success', m);
const warn = m => log('warn', m);
const error = m => log('error', m);

function getLogs() { return logBuffer.slice().reverse(); }
function getRecent(n = 30) { return logBuffer.slice(0, n); }
function clearLogs() { logBuffer.length = 0; send('app:log', { time: new Date().toISOString(), level: 'info', message: 'گزارش‌ها پاک شد.' }); return true; }

/* ---------------- Status hook ---------------- */
// xray.js یا main.js می‌توانند برای ساخت منوی Tray یک callback ثبت کنند
function setStatusHook(fn) { statusHook = typeof fn === 'function' ? fn : null; }
function pushStatus(extra = {}) {
  send('connection:changed', extra);
  if (statusHook) { try { statusHook(extra); } catch {} }
}

/* ---------------- Windows notification ---------------- */
let lastNotifyAt = 0;
function notify(title, body, opts = {}) {
  try {
    const { Notification } = require('electron');
    const store = require('./store');
    let enabled = true;
    try { enabled = !!store.load().notifications; } catch {}
    if (!enabled && !opts.force) return false;
    if (!Notification || !Notification.isSupported()) return false;
    // ضد اسپم: حداقل ۱.۵ ثانیه بین دو اعلان
    const now = Date.now();
    if (!opts.force && now - lastNotifyAt < 1500) return false;
    lastNotifyAt = now;
    let icon;
    try {
      const icons = require('./icons');
      icon = icons.iconFile('icon.png') || icons.iconFile('logo.png') || undefined;
    } catch {}
    const n = new Notification({
      title: String(title || 'NetGozar'),
      body: String(body || ''),
      icon,
      silent: opts.silent !== false,
      timeoutType: 'default'
    });
    if (typeof opts.onClick === 'function') n.on('click', () => { try { opts.onClick(); } catch {} });
    n.show();
    return true;
  } catch { return false; }
}

/* ---------------- Crash safety ---------------- */
function installCrashGuards() {
  process.on('uncaughtException', (err) => {
    try { log('error', 'uncaughtException: ' + (err && err.stack ? err.stack.split('\n').slice(0, 3).join(' | ') : err)); } catch {}
  });
  process.on('unhandledRejection', (reason) => {
    try { log('warn', 'unhandledRejection: ' + (reason && reason.message ? reason.message : reason)); } catch {}
  });
}

module.exports = {
  setWindow, getWindow, send,
  log, info, success, warn, error,
  getLogs, getRecent, clearLogs, logBuffer,
  setStatusHook, pushStatus,
  notify, installCrashGuards
};