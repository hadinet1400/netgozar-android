// core/logger.js — لاگ مرکزی + ارسال رویداد + اعلان ویندوز
// گزارش‌ها روی دیسک هم ذخیره می‌شوند تا با بستن برنامه پاک نشوند.
const fs = require('fs');
const path = require('path');
const logBuffer = [];
const LOG_MAX_BYTES = 2 * 1024 * 1024;   // چرخش در ۲ مگابایت
const LOG_KEEP = 2;                      // app.log + app.1.log
let logFile = '';
let logDirReady = false;

function logDir() {
  try {
    if (logDirReady) return path.dirname(logFile);
    const { app } = require('electron');
    const d = path.join(app.getPath('userData'), 'logs');
    fs.mkdirSync(d, { recursive: true });
    logFile = path.join(d, 'app.log');
    logDirReady = true;
    return d;
  } catch (e) { return ''; }
}

function rotate() {
  try {
    if (!logFile || !fs.existsSync(logFile)) return;
    const st = fs.statSync(logFile);
    if (st.size < LOG_MAX_BYTES) return;
    for (let i = LOG_KEEP - 1; i >= 1; i--) {
      const from = path.join(path.dirname(logFile), 'app.' + i + '.log');
      const to = path.join(path.dirname(logFile), 'app.' + (i + 1) + '.log');
      if (fs.existsSync(from)) { try { fs.renameSync(from, to); } catch (e) {} }
    }
    try { fs.renameSync(logFile, path.join(path.dirname(logFile), 'app.1.log')); } catch (e) {}
  } catch (e) {}
}

function writeDisk(entry) {
  try {
    logDir();
    if (!logFile) return;
    rotate();
    fs.appendFileSync(logFile, entry.time + ' [' + entry.level + '] ' + entry.message + '\n', 'utf8');
  } catch (e) {}
}

/** خواندن گزارش‌های قبلی از دیسک (بعد از اجرای دوباره) */
function loadFromDisk(limit) {
  try {
    logDir();
    if (!logFile || !fs.existsSync(logFile)) return [];
    const txt = fs.readFileSync(logFile, 'utf8');
    const lines = txt.split('\n').filter(Boolean).slice(-(limit || 400));
    return lines.map(function (l) {
      const m = l.match(/^(\S+) \[(\w+)\] ([\s\S]*)$/);
      return m ? { time: m[1], level: m[2], message: m[3] } : { time: '', level: 'info', message: l };
    }).reverse();
  } catch (e) { return []; }
}

function logFilePath() { try { logDir(); return logFile; } catch (e) { return ''; } }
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
  writeDisk(entry);
  send('app:log', localize(entry));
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

/** نسخهٔ ترجمه‌شدهٔ یک ردیف گزارش برای نمایش (ذخیره دست‌نخورده می‌ماند) */
function localize(entry) {
  try {
    const mt = require('./i18n-main').t;
    return { time: entry.time, level: entry.level, message: mt(entry.message) };
  } catch (e) { return entry; }
}

function getLogs() {
  const rows = logBuffer.length ? logBuffer.slice().reverse() : loadFromDisk(400).reverse();
  return rows.map(localize);
}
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
    let mt = (x) => x;
    try { mt = require('./i18n-main').t; } catch (e) {}
    const n = new Notification({
      title: String(mt(title || 'NetGozar')),
      body: String(mt(body || '')),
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
  getLogs, getRecent, clearLogs, logBuffer, loadFromDisk, logFilePath,
  setStatusHook, pushStatus,
  notify, installCrashGuards
};