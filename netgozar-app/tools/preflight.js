'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.join(__dirname, '..');
const errors = [];

function fail(msg) { errors.push(msg); }

function exists(rel) {
  return fs.existsSync(path.join(ROOT, rel));
}

function checkRequired() {
  const required = [
    'main.js',
    'preload.js',
    'package.json',
    'renderer/index.html',
    'renderer/app.js',
    'renderer/styles.css'
  ];
  required.forEach(rel => {
    if (!exists(rel)) fail(`Missing required file: ${rel}`);
  });
}

function checkSyntax() {
  const targets = ['main.js', 'preload.js', 'renderer/app.js'];
  const coreDir = path.join(ROOT, 'core');
  if (fs.existsSync(coreDir)) {
    fs.readdirSync(coreDir)
      .filter(f => f.endsWith('.js'))
      .forEach(f => targets.push('core/' + f));
  }

  targets.forEach(rel => {
    const full = path.join(ROOT, rel);
    if (!fs.existsSync(full)) return;
    try {
      execFileSync(process.execPath, ['--check', full], { stdio: 'pipe' });
    } catch (e) {
      fail(`Syntax error in ${rel}: ${String(e.stderr || e.message).trim()}`);
    }
  });
}

function checkCss() {
  const file = path.join(ROOT, 'renderer/styles.css');
  if (!fs.existsSync(file)) return;
  const css = fs.readFileSync(file, 'utf8');

  const opens = (css.match(/\/\*/g) || []).length;
  const closes = (css.match(/\*\//g) || []).length;
  if (opens !== closes) {
    fail(`styles.css comment balance mismatch: ${opens} open vs ${closes} close`);
  }

  if (/<\/?em>/i.test(css)) {
    fail('styles.css contains HTML <em> corruption');
  }

  if (/^\s*,\s*::before/m.test(css)) {
    fail('styles.css universal selector is missing "*"');
  }
}

function checkPackage() {
  const file = path.join(ROOT, 'package.json');
  if (!fs.existsSync(file)) return;
  let pkg;
  try { pkg = JSON.parse(fs.readFileSync(file, 'utf8')); }
  catch (e) { fail('package.json is not valid JSON'); return; }

  if (!pkg.main) fail('package.json missing "main"');
  if (pkg.main && !exists(pkg.main)) fail(`package.json main not found: ${pkg.main}`);
}

function checkSecrets() {
  try {
    execFileSync(process.execPath, [path.join(ROOT, 'tools/secret-scan.js')], { stdio: 'inherit' });
  } catch (e) {
    fail('Secret scan failed');
  }
}

function main() {
  checkRequired();
  checkSyntax();
  checkCss();
  checkPackage();
  checkSecrets();

  if (errors.length) {
    console.error('\nPreflight failed:');
    errors.forEach(e => console.error('  - ' + e));
    process.exit(1);
  }

  console.log('Preflight passed.');
}

main();