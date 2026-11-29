'use strict';
/**
 * core/i18n-main.js — ترجمهٔ متن‌هایی که فرایند اصلی می‌سازد
 *
 * منوی آیکون کنار ساعت (Tray)، منوی راست‌کلیک، عنوان پنجره‌های انتخاب فایل
 * و اعلان‌های ویندوز از این‌جا ترجمه می‌شوند. زبان از تنظیمات کاربر خوانده
 * می‌شود (همان مقداری که در رابط کاربری انتخاب شده).
 */
let store = null;
try { store = require('./store'); } catch (e) { store = null; }

function lang() {
  try { return (store && store.load && store.load().language) === 'en' ? 'en' : 'fa'; } catch (e) { return 'fa'; }
}

const EN = {
  // --- منوی تری ---
  'در حال اتصال…': 'Connecting…',
  'قطع — برای اتصال کلیک کن': 'Disconnected — click to connect',
  'سرور': 'server',
  'متصل': 'Connected',
  'قطع': 'Disconnected',
  'متصل (ناپایدار) · ': 'Connected (unstable) · ',
  'متصل · ': 'Connected · ',
  'قطع اتصال': 'Disconnect',
  'اتصال': 'Connect',
  'اتصال به سریع‌ترین سرور': 'Connect to fastest server',
  'تست سرعت': 'Speed test',
  'حالت هوشمند': 'Smart mode',
  'Kill Switch': 'Kill Switch',
  'پروکسی سیستم': 'System proxy',
  'مصرف امروز: ': "Today's usage: ",
  'نمایش برنامه': 'Show app',
  'بررسی بروزرسانی': 'Check for updates',
  'خروج': 'Quit',

  // --- منوی راست‌کلیک ---
  'بازگردانی': 'Undo',
  'انجام دوباره': 'Redo',
  'بریدن': 'Cut',
  'کپی': 'Copy',
  'چسباندن': 'Paste',
  'چسباندن بدون قالب': 'Paste as plain text',
  'حذف': 'Delete',
  'انتخاب همه': 'Select all',
  'کپی متن': 'Copy text',
  'جستجو در سرورها': 'Search servers',
  'باز کردن لینک': 'Open link',
  'کپی آدرس لینک': 'Copy link address',
  'بارگذاری مجدد': 'Reload',
  'بزرگ‌نمایی': 'Zoom in',
  'کوچک‌نمایی': 'Zoom out',
  'اندازهٔ واقعی': 'Actual size',
  'تمام‌صفحه': 'Toggle full screen',
  'نمایش': 'Show',
  'ویرایش': 'Edit',

  // --- پنجره‌های انتخاب فایل ---
  'انتخاب هسته': 'Select core',
  'انتخاب برنامه': 'Select executable',

  // --- اعلان‌ها و پیام‌های وضعیت ---
  'متصل شدی به ': 'Connected to ',
  'اتصال قطع شد': 'Connection lost',
  'اتصال قطع شد': 'Connection lost',
  'تونل پاسخ نمی‌دهد — سرور دیگری امتحان کن': 'Tunnel is not responding — try another server',
  'تونل پاسخ نداد — تلاش برای سرور دیگر': 'Tunnel did not respond — trying another server',
  'اتصال ناگهانی قطع شد': 'Connection dropped unexpectedly',
  'حجم تمام شد — برای خرید به ربات بله مراجعه کنید.': 'Data exhausted — buy more in the Bale bot.',
  'حجم تمام شد — از ربات بله خرید کنید.': 'Data exhausted — buy more in the Bale bot.',
  // --- گزارش‌ها (صفحهٔ Logs و نوتیفیکیشن‌ها) ---
  'اتصال برقرار شد: ': 'Connected: ',
  'اتصال قطع شد.': 'Disconnected.',
  'اتصال مجدد به همان سرور ناموفق: ': 'Reconnect to the same server failed: ',
  'انتخاب بهترین سرور…': 'Choosing the best server…',
  'اپراتور': 'ISP',
  'حجم شما تمام شد — اتصال قطع می‌شود.': 'Your data is exhausted — disconnecting.',
  'دستگاه در پنل مدیریت ثبت شد.': 'Device registered in the admin panel.',
  'رمزنگاری سیستم در دسترس نیست؛ تنظیمات به‌صورت ساده ذخیره شد.': 'System encryption is unavailable; settings stored in plain text.',
  'سریال از این دستگاه حذف شد.': 'Serial removed from this device.',
  'سریال فعال شد: ': 'Serial activated: ',
  'فایل‌های همراه پیدا نشد: ': 'Companion files not found: ',
  'قوانین مسیریابی صادر شد.': 'Routing rules exported.',
  'مسیر هسته تنظیم شد: ': 'Core path set: ',
  'نسخه جدید: ': 'New version: ',
  'نگهبان: تونل پاسخ نداد (': 'Watchdog: tunnel did not respond (',
  'هیچ فایل xray.exe معتبری روی سیستم پیدا نشد.': 'No valid xray.exe was found on this system.',
  'پایش پینگ شروع شد': 'Ping monitoring started',
  'پایش پینگ متوقف شد': 'Ping monitoring stopped',
  'پروکسی جا‌مانده پاکسازی شد.': 'Leftover proxy was cleaned up.',
  'پشتیبان بازیابی شد.': 'Backup restored.',
  'پشتیبان ذخیره شد.': 'Backup saved.',
  'آپدیت آماده نصب است.': 'Update is ready to install.',
  'آیکون‌های پیش‌فرض ساخته شد.': 'Default icons were built.',
  'دانلود آپدیت…': 'Downloading update…',
  'دانلود خودکار آپدیت…': 'Auto-downloading update…',
  'جستجوی خودکار هسته Xray روی کل سیستم…': 'Scanning the whole system for the Xray core…',
  'Kill Switch فعال شد': 'Kill Switch enabled',
  ' (سخت‌گیر)': ' (strict)',
  'Kill Switch غیرفعال شد.': 'Kill Switch disabled.',
  'حالت بازی خاموش شد': 'Game mode turned off',
  'حالت بازی فعال شد: ': 'Game mode enabled: ',
  '» با ': '” with ',
  '» بروز شد: ': '” updated: ',
  ' سرور اضافه شد': ' servers added',
  ' سرور': ' servers',
  ' موفق، ': ' ok, ',
  ' ناموفق': ' failed',
  '— مسیریابی هوشمند محدود می‌شود.': '— smart routing is limited.',
  ') — جستجوی مجدد…': ') — searching again…',
  'تست DNS: ': 'DNS test: ',
  'اشتراک ابری همگام شد: ': 'Cloud subscription synced: ',
  'بروزرسانی اشتراک‌ها: ': 'Refreshing subscriptions: ',
  'ساخت آیکون پیش‌فرض ناموفق: ': 'Building default icons failed: ',
  'مسیر هسته معتبر نیست (': 'Core path is not valid (',
  'هسته پیدا و تنظیم شد: ': 'Core found and set: ',
  'اشتراک «': 'Subscription “',
  'بازی سفارشی «': 'Custom game “',
  'انتخاب بهترین سرور انجام شد.': 'Best server selected.',
  'اتصال ناگهانی قطع شد (کد ': 'Connection dropped unexpectedly (code ',
  'حالت مسیریابی: ': 'Routing mode: ',
  'نیاز به ورود مدیر': 'Admin login required',
  'سرور پاسخ نداد': 'Server did not respond',
  'سروری انتخاب نشده.': 'No server selected.',
  'اول وصل شو.': 'Connect first.',
  'هسته Xray آماده نیست': 'Xray core is not ready',
  'هسته در دسترس نیست': 'Core is not available',
  'پورت ': 'Port ',
  'اشغال است.': 'is in use.',
  'کانفیگ نامعتبر': 'Invalid config',
  'تونل پاسخ نداد.': 'Tunnel did not respond.',
  'لینک معتبر نیست.': 'Link is not valid.',
  'آدرس نامعتبر': 'Invalid address',
  'فقط https مجاز است': 'Only https is allowed',
  'زمان درخواست تمام شد.': 'Request timed out.',
  'خطای شبکه': 'Network error',


  'دستگاه در پنل مدیریت ثبت شد.': 'Device registered in the admin panel.',
  'موتور اتصال آماده است': 'Connection engine is ready',
  'هسته آماده است': 'Core is ready',
  'برنامه آماده است · نسخه ': 'App is ready · version ',
  'سروری نیست': 'No servers',
  'عملیات ناموفق بود': 'Operation failed',
  'ماژول لایسنس نیست': 'License module missing',
  'ماژول اتصال نیست': 'Connection module missing',
  'ماژول بروزرسانی در دسترس نیست': 'Update module is not available',
  'هسته در دسترس نیست': 'Core is not available',
  'اتصال از تری: ': 'Connect from tray: ',
  'تست سرعت از تری: ': 'Speed test from tray: ',
  'حالت مسیریابی: ': 'Routing mode: ',
  '— برای اعمال دوباره وصل شو': '— reconnect to apply',
  'سریع‌ترین: ': 'Fastest: ',
  'هوشمند': 'Smart',
  'سراسری': 'Global',
};

function t(s) {
  const str = String(s == null ? '' : s);
  if (lang() !== 'en') return str;
  const hit = EN[str];
  if (hit) return hit;
  // «اتصال قطع شد — نام سرور»
  const dash = str.split(' — ');
  if (dash.length > 1 && EN[dash[0]]) return EN[dash[0]] + ' — ' + dash.slice(1).join(' — ');
  // پیشوندها: «برچسب: مقدار»، «متصل شدی به نام‌سرور»
  const keys = Object.keys(EN).filter(k => /[:\s]$/.test(k)).sort((a, b) => b.length - a.length);
  for (const k of keys) {
    if (str.startsWith(k)) return EN[k] + str.slice(k.length);
  }
  return str;
}

module.exports = { t, lang, EN };
