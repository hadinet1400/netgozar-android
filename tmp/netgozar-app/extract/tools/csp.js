#!/usr/bin/env node
// پس از هر ویرایش JS داخل HTML، این را اجرا کنید تا هش‌های CSP بازسازی شوند:
//   node tools/csp.js index.html app.html core.html setup.html
const fs = require('fs'), crypto = require('crypto');
for (const f of process.argv.slice(2)) {
  let s = fs.readFileSync(f, 'utf8');
  const hs = [];
  const re = /<script(?:\s[^>]*)?>([\s\S]*?)<\/script>/g; let m;
  while ((m = re.exec(s))) hs.push("'sha256-" + crypto.createHash('sha256').update(m[1], 'utf8').digest('base64') + "'");
  const csp = "default-src 'self'; script-src 'self' " + hs.join(' ') +
    "; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self'; " +
    "frame-src 'self'; frame-ancestors 'self'; base-uri 'none'; form-action 'self'; object-src 'none'";
  s = s.replace(/(<meta http-equiv="Content-Security-Policy" content=")[^"]*(")/, (_, a, b) => a + csp + b);
  fs.writeFileSync(f, s);
  console.log('CSP updated:', f, '(' + hs.length + ' script)');
}
