'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.join(__dirname, '..');

const GITIGNORE = `# dependencies
node_modules/

# build output
dist/
release/
out/
*.exe
*.msi
*.zip
*.7z
*.dmg
*.pkg
*.AppImage
*.deb
*.rpm
*.blockmap

# logs / reports
*.log
build-log.txt
reports/
diagnose.txt

# runtime user data
usage.json
license.json
netgozar.json
notices.json
app.lock
*.download
*.tmp
*.bak
*.bak2
*.bak3
*.bak4
*.rejected

# secrets / local config
api/config.php
api/cache/
api/uploads/
api/core/files/
.env
.env.*
!.env.example
ادرس سایت.txt

# editor / OS
.vscode/
.idea/
.DS_Store
Thumbs.db
`;

function writeIfMissing(rel, content) {
  const full = path.join(ROOT, rel);
  if (!fs.existsSync(full)) {
    fs.mkdirSync(path.dirname(full), { recursive: true });
    fs.writeFileSync(full, content, 'utf8');
    console.log('Created ' + rel);
  }
}

function isGitRepo() {
  try {
    execFileSync('git', ['rev-parse', '--is-inside-work-tree'], { cwd: ROOT, stdio: 'pipe' });
    return true;
  } catch (e) {
    return false;
  }
}

function untrackSensitive() {
  if (!isGitRepo()) return;

  let tracked;
  try {
    tracked = execFileSync('git', ['ls-files', '-z'], { cwd: ROOT, encoding: 'utf8' })
      .split('\0').filter(Boolean);
  } catch (e) {
    return;
  }

  const patterns = [
    /^api\/config\.php$/i,
    /^usage\.json$/i,
    /^license\.json$/i,
    /^netgozar\.json$/i,
    /^notices\.json$/i,
    /^ادرس سایت\.txt$/i,
    /\.log$/i,
    /^build-log\.txt$/i,
    /^diagnose\.txt$/i,
    /^dist\//i,
    /\.exe$/i,
    /\.msi$/i,
    /\.zip$/i
  ];

  const remove = tracked.filter(f => patterns.some(re => re.test(f)));
  if (!remove.length) return;

  console.log('Removing sensitive files from git index (kept on disk):');
  remove.forEach(f => console.log('  ' + f));

  try {
    execFileSync('git', ['rm', '--cached', '--', ...remove], { cwd: ROOT, stdio: 'inherit' });
  } catch (e) {
    console.error('Could not untrack some files:', e.message);
  }
}

function main() {
  writeIfMissing('.gitignore', GITIGNORE);
  untrackSensitive();

  try {
    execFileSync(process.execPath, [path.join(ROOT, 'tools/preflight.js')], { cwd: ROOT, stdio: 'inherit' });
  } catch (e) {
    process.exit(1);
  }

  console.log('\nRepository is ready for GitHub.');
  console.log('If any secret was previously committed, rotate it now.');
}

main();