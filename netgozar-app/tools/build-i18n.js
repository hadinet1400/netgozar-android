'use strict';
/**
 * tools/build-i18n.js — ساخت renderer/i18n-en.js از i18n-en.json
 *
 * چون برنامه از file:// اجرا می‌شود، fetch روی JSON ممکن است محدود شود؛
 * پس دیکشنری به‌صورت فایل JS بارگذاری می‌شود.
 */
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const SRC = path.join(ROOT, 'renderer', 'i18n-en.json');
const OUT = path.join(ROOT, 'renderer', 'i18n-en.js');

const dict = JSON.parse(fs.readFileSync(SRC, 'utf8'));
const body = JSON.stringify(dict, null, 0);
fs.writeFileSync(OUT, '/* تولیدشده از i18n-en.json — دست نزنید؛ با tools/build-i18n.js بسازید */\nwindow.NG_I18N_EN = ' + body + ';\n', 'utf8');
console.log('i18n-en.js نوشته شد — ' + Object.keys(dict).length + ' کلید.');
