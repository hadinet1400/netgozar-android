'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.join(__dirname, '..');
const MAX_SIZE = 5 * 1024 * 1024;

const SKIP_DIRS = new Set([
  'node_modules', 'dist', '.git', 'release', 'out', 'reports'
]);

const SKIP_EXT = new Set([
  '.png', '.jpg', '.jpeg', '.webp', '.ico', '.gif',
  '.mp4', '.webm', '.woff', '.woff2', '.ttf',
  '.exe', '.dll', '.dat', '.zip', '.7z', '.msi'
]);

const SENSITIVE_PATHS = [
  /^api\/config\.php$/i,
  /^usage\.json$/i,
  /^license\.json$/i,
  /^netgozar\.json$/i,
  /^notices\.json$/i,
  /^ادرس سایت\.txt$/i,
  /\.log$/i,
  /^build-log\.txt$/i,
  /^diagnose\.txt$/i
];

const PLACEHOLDER = /change_me|placeholder|example|your_|xxx|dummy|sample|test/i;

const PATTERNS = [
  { name: 'private key', re: /-----BEGIN (?:RSA |EC |OPENSSH |PGP )?PRIVATE KEY-----/ },
  { name: 'telegram bot token', re: /\b\d{6,}:[A-Za-z0-9_-]{30,}\b/ },
  { name: 'AWS access key', re: /\bAKIA[0-9A-Z]{16}\b/ },
  { name: 'GitHub token', re: /\b(?:ghp|github_pat)_[A-Za-z0-9_]{20,}\b/ },
  { name: 'Slack token', re: /\bxox[baprs]-[A-Za-z0-9-]{10,}\b/ },
  { name: 'OpenAI-style key', re: /\bsk-[A-Za-z0-9]{20,}\b/ },
  // نمونه‌های قالب سریال (XXXX و A1B2-C3D4-E5F6) کلید واقعی نیستند
  { name: 'NetGozar serial', re: /\bNG-(?!(?:X{4}|A1B2)-(?:X{4}|C3D4)-(?:X{4}|E5F6)\b)[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}\b/ }
];

function gitFiles() {
  try {
    const out = execFileSync('git', ['ls-files', '-z'], { cwd: ROOT, encoding: 'utf8' });
    return out.split('\0').filter(Boolean);
  } catch (e) {
    return null;
  }
}

function walk(dir, base, out) {
  let entries;
  try { entries = fs.readdirSync(dir, { withFileTypes: true }); } catch (e) { return; }
  for (const ent of entries) {
    const full = path.join(dir, ent.name);
    const rel = path.relative(base, full).replace(/\\/g, '/');
    if (ent.isDirectory()) {
      if (!SKIP_DIRS.has(ent.name)) walk(full, base, out);
    } else {
      out.push(rel);
    }
  }
}

function listFiles() {
  const git = gitFiles();
  if (git) return git;
  const out = [];
  walk(ROOT, ROOT, out);
  return out;
}

function isSensitivePath(rel) {
  return SENSITIVE_PATHS.some(re => re.test(rel));
}

function scanContent(rel, text) {
  const findings = [];

  for (const p of PATTERNS) {
    const m = text.match(p.re);
    if (m) findings.push({ file: rel, type: p.name, sample: m[0].slice(0, 12) + '…' });
  }

  const secretAssign = /(?:DB_PASS|DB_PASSWORD|auth_secret|AUTH_SECRET|bot_token|BOT_TOKEN|secret)\s*['"]?\s*[:=]\s*['"]([^'"]{8,})['"]/gi;
  let m;
  while ((m = secretAssign.exec(text))) {
    const value = m[1];
    if (!PLACEHOLDER.test(value)) {
      findings.push({ file: rel, type: 'hardcoded secret', sample: value.slice(0, 8) + '…' });
    }
  }

  return findings;
}

function main() {
  const files = listFiles();
  const findings = [];
  const large = [];

  for (const rel of files) {
    const full = path.join(ROOT, rel);
    let st;
    try { st = fs.statSync(full); } catch (e) { continue; }
    if (!st.isFile()) continue;

    if (isSensitivePath(rel)) {
      findings.push({ file: rel, type: 'sensitive file tracked', sample: '' });
    }

    if (st.size > MAX_SIZE) {
      large.push({ file: rel, size: st.size });
    }

    const ext = path.extname(rel).toLowerCase();
    if (SKIP_EXT.has(ext)) continue;
    if (st.size > 2 * 1024 * 1024) continue;

    let text;
    try { text = fs.readFileSync(full, 'utf8'); } catch (e) { continue; }
    findings.push(...scanContent(rel, text));
  }

  if (large.length) {
    console.error('Oversized files (>5 MB):');
    large.forEach(f => console.error(`  ${f.file}  ${(f.size / 1048576).toFixed(1)} MB`));
  }

  if (findings.length) {
    console.error('Sensitive findings:');
    findings.forEach(f => console.error(`  [${f.type}] ${f.file} ${f.sample}`));
  }

  if (large.length || findings.length) {
    console.error('\nSecret scan failed. Remove or rotate these items before publishing.');
    process.exit(1);
  }

  console.log('Secret scan passed.');
}

main();