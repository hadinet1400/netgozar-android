const fs=require('fs'),path=require('path'),cp=require('child_process');
const ROOT=path.resolve(__dirname,'..');
const src=process.argv[2],dest=process.argv[3];
if(!src||!dest){console.log('Usage: node tools/import-code.js <source.txt> <dest/file.js>');process.exit(1)}
const abs=path.join(ROOT,dest);
let raw=fs.readFileSync(path.resolve(src),'utf8');
if(raw.charCodeAt(0)===0xFEFF)raw=raw.slice(1);
let lines=raw.split(/\r?\n/);

// حذف خطوط markdown
const bad=[];
lines=lines.filter(function(l,i){
  const t=l.trim();
  let why=null;
  if(/^#{1,6}\s/.test(t))why='heading';
  else if(/^```/.test(t))why='fence';
  else if(/^\|.*\|$/.test(t)&&t.split('|').length>2)why='table';
  else if(/^>\s/.test(t))why='quote';
  else if(/^(?:[-*_]\s*){3,}$/.test(t))why='hr';
  else if(/^[•✅❌⚠️🔴🟡📦📁🎯💡🚀📄🔧🔍]/.test(t))why='report-line';
  else if(/#{1,6}\s/.test(l)&&/['"`]/.test(l))why='code+heading glued';
  else if(/^\*\*.*\*\*:?$/.test(t))why='bold-only';
  if(why){bad.push((i+1)+' ['+why+'] '+t.slice(0,90));return false}
  return true;
});

// حذف ته/سر خالی
while(lines.length&&!lines[0].trim())lines.shift();
while(lines.length&&!lines[lines.length-1].trim())lines.pop();
const code=lines.join('\n')+'\n';

console.log('\n=== IMPORT ===');
console.log('source lines : '+raw.split(/\r?\n/).length);
console.log('clean lines  : '+lines.length);
console.log('removed      : '+bad.length);
bad.slice(0,40).forEach(b=>console.log('  x '+b));
if(bad.length>40)console.log('  ... +'+(bad.length-40)+' more');

// تست سینتکس قبل از ذخیره
const tmp=path.join(ROOT,'.import-tmp'+path.extname(abs));
fs.writeFileSync(tmp,code,'utf8');
let ok=true,msg='';
if(/\.(js|mjs|cjs)$/i.test(abs)){
  const r=cp.spawnSync(process.execPath,['--check',tmp],{encoding:'utf8'});
  ok=r.status===0;
  if(!ok){
    const c=String(r.stderr||'').replace(/\x1b\[[0-9;]*m/g,'').split('\n');
    msg=(c.find(l=>/^SyntaxError/.test(l))||'')+' @ '+(c.find(l=>/\.js:\d+/.test(l))||'');
  }
}
fs.unlinkSync(tmp);

if(!ok){
  console.log('\nSYNTAX FAIL — file NOT written');
  console.log(msg);
  fs.writeFileSync(abs+'.rejected',code,'utf8');
  console.log('saved as: '+dest+'.rejected  (for inspection)');
  process.exit(1);
}
if(fs.existsSync(abs))fs.copyFileSync(abs,abs+'.bak');
fs.mkdirSync(path.dirname(abs),{recursive:true});
fs.writeFileSync(abs,code,'utf8');
console.log('\nOK — written: '+dest+'  ('+Buffer.byteLength(code)+' bytes)');
console.log('backup: '+dest+'.bak');