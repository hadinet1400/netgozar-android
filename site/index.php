<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="color-scheme" content="dark">
<meta name="theme-color" content="#04080f">
<title>NetGozar — تحریم‌شکن هوشمند ویندوز | دانلود رایگان</title>
<meta name="description" id="mDesc" content="NetGozar تحریم‌شکن ویندوز با هستهٔ Xray، DNS امن، مسیریابی هوشمند ایرانی و بهینه‌ساز بازی. دانلود رایگان + خرید اشتراک پرسرعت.">
<meta name="keywords" id="mKeys" content="تحریم شکن,دانلود vpn,xray,دی ان اس امن,تحریم شکن ویندوز,نت گذر">
<meta property="og:type" content="website">
<meta property="og:title" id="ogTitle" content="NetGozar — اینترنت آزاد، بدون مرز">
<meta property="og:description" id="ogDesc" content="تحریم‌شکن هوشمند ویندوز با هستهٔ Xray. دانلود رایگان و اتصال با یک کلیک.">
<meta property="og:image" id="ogImg" content="/assets/icon.png">
<link rel="icon" href="/assets/icon.png">
<style>
/* ============ 1. TOKENS ============ */
:root{
--bg:#04080f;--bg2:#071120;--sf:#0b1728;--sf2:#102338;--sf3:#16304a;--ov:#081422;
--ln:rgba(120,180,225,.13);--ln2:rgba(120,180,225,.26);--ln3:rgba(120,180,225,.44);
--tx:#eaf4ff;--warm:#fdf6ec;--mu:#93aec8;--fa:#5f7c98;
--te:#2dd4bf;--cy:#22d3ee;--bl:#4d8dff;--vi:#a879ff;--mg:#ff4fa3;--am:#ffb020;--ac:#a3e635;
--ok:#31d68a;--wn:#ffb020;--dg:#ff5470;
--a1:#2dd4bf;--a2:#22d3ee;--a3:#a879ff;
--a1s:rgba(45,212,191,.12);--a1b:rgba(45,212,191,.34);--a1g:rgba(45,212,191,.30);
--a2s:rgba(34,211,238,.12);--a2b:rgba(34,211,238,.32);--a2g:rgba(34,211,238,.34);
--a3s:rgba(168,121,255,.12);--a3b:rgba(168,121,255,.32);
--acs:rgba(163,230,53,.12);--acb:rgba(163,230,53,.34);
--hd:70px;--r:16px;--rl:26px;--rs:11px;--gap:16px;--glow:26px;--fs:1;
--ez:cubic-bezier(.22,.9,.24,1);--fast:.16s;--mid:.3s;
--s1:0 2px 10px rgba(0,0,0,.34);--s2:0 16px 44px rgba(0,0,0,.44);--s3:0 34px 92px rgba(0,0,0,.62);
--max:1220px}
/* ============ 2. RESET ============ */
*,*::before,*::after{box-sizing:border-box}
html{scroll-behavior:smooth;-webkit-text-size-adjust:100%}
html,body{max-width:100%;overflow-x:hidden}
body{margin:0;background:var(--bg);color:var(--tx);font-family:"Vazirmatn","Segoe UI",Tahoma,system-ui,sans-serif;font-size:calc(15px * var(--fs));line-height:1.85;-webkit-font-smoothing:antialiased;text-rendering:optimizeLegibility}
h1,h2,h3,h4,p,ul,ol,figure,pre{margin:0}
ul,ol{padding:0;list-style:none}
button,input,select,textarea{font:inherit;color:inherit}
button{border:0;background:none;cursor:pointer;touch-action:manipulation}
button:disabled{opacity:.5;cursor:not-allowed}
a{color:inherit;text-decoration:none}
img,svg{display:block;max-width:100%}
code,pre,.mono{font-family:"Cascadia Mono",Consolas,"Courier New",monospace}
[hidden]{display:none!important}
:focus-visible{outline:2px solid var(--a2);outline-offset:3px;border-radius:8px}
::selection{background:rgba(34,211,238,.32);color:#fff}
/* ============ 3. SCROLLBARS ============ */
*{scrollbar-width:thin;scrollbar-color:var(--a1b) rgba(120,180,225,.06)}
::-webkit-scrollbar{width:11px;height:11px}
::-webkit-scrollbar-track{background:rgba(120,180,225,.05);border-radius:99px;margin:2px}
::-webkit-scrollbar-thumb{background:linear-gradient(180deg,var(--a1),var(--a3));border-radius:99px;border:3px solid transparent;background-clip:padding-box}
::-webkit-scrollbar-thumb:hover{background:linear-gradient(180deg,var(--a2),var(--mg));background-clip:padding-box}
::-webkit-scrollbar-corner{background:transparent}
/* ============ 4. AMBIENT ============ */
.fx{position:fixed;inset:0;z-index:0;pointer-events:none;overflow:hidden}
.fx i{position:absolute;display:block;border-radius:50%;filter:none;opacity:.14;will-change:auto}
.fx .a{width:620px;height:620px;top:-260px;right:-180px;background:radial-gradient(circle at 35% 35%,var(--a2),var(--a3) 62%,transparent 72%);opacity:.18;animation:dr1 28s var(--ez) infinite alternate}
.fx .b{width:540px;height:540px;bottom:-240px;left:-120px;background:radial-gradient(circle at 60% 40%,var(--a1),var(--bl) 58%,transparent 72%);opacity:.15;animation:dr2 34s var(--ez) infinite alternate}
.fx .c{width:420px;height:420px;top:42%;left:46%;background:radial-gradient(circle,var(--mg),transparent 68%);opacity:.07;animation:dr3 40s var(--ez) infinite alternate}
@keyframes dr1{to{transform:translate3d(-80px,60px,0) scale(1.14)}}
@keyframes dr2{to{transform:translate3d(70px,-50px,0) scale(1.1)}}
@keyframes dr3{to{transform:translate3d(-60px,-70px,0) scale(1.2)}}
.grain{display:none;position:fixed;inset:0;z-index:1;pointer-events:none;opacity:.045;mix-blend-mode:overlay;background-image:url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 160 160'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.85' numOctaves='4' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E")}
body.lite .fx,body.lite .grain{display:none}
body.lite *{animation:none!important;transition:none!important;backdrop-filter:none!important}
@media(max-width:1023px),(hover:none),(prefers-reduced-motion:reduce){
  .fx i{animation:none!important}
  .fx .c{display:none}
  body:not(.lite) .hdr{backdrop-filter:blur(10px)}
  body:not(.lite) .dw .sc{backdrop-filter:none}
}
@media(max-width:720px){.fx i{opacity:.10}}
@media(max-width:420px){.fx .c{display:none}}
body.lite .card,body.lite .plan,body.lite .dlc{box-shadow:none}
body.paused *,body.paused *::before,body.paused *::after{animation-play-state:paused!important}
/* لایه‌های تزئینی اورب و نوار متحرک: بدون کار اضافه در پس‌زمینه */
main>section:not(#home),footer{content-visibility:auto;contain-intrinsic-size:auto 720px}
@media(hover:none){
  .plan:hover,.dlc:hover,.card.feat:hover{transform:none}
  .fx i{animation:none!important}
}
@media(min-width:1600px){.grain{display:block}}
@media(prefers-reduced-motion:reduce){.fx i{animation:none}*{animation-duration:.01ms!important;transition-duration:.01ms!important}}
/* ============ 5. LAYOUT ============ */
.wrap{width:min(var(--max),100% - 32px);margin-inline:auto}
.prog{position:fixed;top:0;left:0;right:0;height:3px;z-index:120;pointer-events:none}
.prog i{display:block;height:100%;width:0;background:linear-gradient(90deg,var(--a1),var(--a2),var(--a3));box-shadow:0 0 14px var(--a2g)}
main{position:relative;z-index:2;padding-top:var(--hd)}
section{position:relative;padding:clamp(52px,7vw,92px) 0;scroll-margin-top:calc(var(--hd) + 14px)}
.sh{max-width:730px;margin:0 auto clamp(28px,4vw,44px);text-align:center}
.sh .kb{display:inline-flex;align-items:center;gap:7px;padding:6px 14px;border-radius:99px;font-size:11px;font-weight:800;letter-spacing:1.2px;font-family:Consolas,monospace;color:var(--a2);background:var(--a2s);border:1px solid var(--a2b);margin-bottom:14px}
.sh h2{font-size:clamp(25px,4vw,38px);font-weight:900;letter-spacing:-.8px;line-height:1.35}
.sh h2 em{font-style:normal;background:linear-gradient(120deg,var(--a1),var(--a2),var(--a3));-webkit-background-clip:text;background-clip:text;color:transparent}
.sh p{margin-top:12px;color:var(--mu);font-size:clamp(13.5px,1.6vw,15.5px)}
.reveal{opacity:1;transform:none}
html.js .reveal{opacity:0;transform:translateY(26px);transition:opacity .7s var(--ez),transform .7s var(--ez)}
html.js .reveal.in{opacity:1;transform:none}
html.js body.lite .reveal{opacity:1;transform:none}
.grid{display:grid;gap:var(--gap)}
.g2{grid-template-columns:repeat(auto-fit,minmax(320px,1fr))}
.g3{grid-template-columns:repeat(auto-fit,minmax(268px,1fr))}
.skip{position:absolute;top:-60px;right:16px;z-index:200;padding:10px 16px;border-radius:0 0 12px 12px;background:var(--a2);color:#041820;font-weight:800;transition:top var(--fast)}
.skip:focus{top:0}
/* ============ 6. HEADER ============ */
.hdr{position:fixed;top:0;left:0;right:0;z-index:100;height:var(--hd);display:flex;align-items:center;background:linear-gradient(180deg,rgba(4,8,15,.92),rgba(4,8,15,.72));border-bottom:1px solid transparent;transition:border-color var(--mid),background var(--mid),box-shadow var(--mid)}
body:not(.lite) .hdr{backdrop-filter:blur(16px) saturate(1.3)}
.hdr.stuck{border-bottom-color:var(--ln2);box-shadow:0 10px 34px rgba(0,0,0,.45);background:linear-gradient(180deg,rgba(6,14,25,.97),rgba(6,14,25,.9))}
.hdr .wrap{display:flex;align-items:center;gap:14px}
.logo{display:flex;align-items:center;gap:10px;flex:0 0 auto}
.logo .m{width:40px;height:40px;flex:0 0 auto;border-radius:13px;display:grid;place-items:center;font-weight:900;font-size:15px;color:#041820;background:linear-gradient(140deg,var(--a1),var(--a2) 60%,var(--a3));box-shadow:0 8px 22px var(--a2g)}
.logo b{display:block;font-size:16.5px;font-weight:900;letter-spacing:-.3px;line-height:1.25}
.logo span{display:block;font-size:9px;color:var(--fa);font-family:Consolas,monospace;letter-spacing:1.2px}
.nav{display:flex;align-items:center;gap:2px;flex:1;justify-content:center;min-width:0}
.nav a{position:relative;padding:9px 11px;border-radius:10px;font-size:13px;font-weight:700;color:var(--mu);white-space:nowrap;transition:color var(--fast),background var(--fast)}
.nav a:hover{color:var(--tx);background:rgba(120,180,225,.07)}
.nav a.on{color:var(--warm)}
.nav a.on::after{content:"";position:absolute;bottom:2px;left:50%;transform:translateX(-50%);width:16px;height:2px;border-radius:2px;background:linear-gradient(90deg,var(--a1),var(--a2))}
.hact{display:flex;align-items:center;gap:8px;flex:0 0 auto}
.burger{display:none;width:42px;height:42px;border-radius:12px;place-items:center;color:var(--mu);border:1px solid var(--ln2);background:rgba(120,180,225,.05)}
/* ============ 7. BUTTONS ============ */
.btn{display:inline-flex;align-items:center;justify-content:center;gap:8px;padding:12px 20px;border-radius:13px;font-size:13.5px;font-weight:800;white-space:nowrap;min-height:46px;border:1px solid var(--ln2);background:rgba(120,180,225,.06);color:var(--tx);transition:transform var(--fast),box-shadow var(--fast),border-color var(--fast),background var(--fast)}
.btn:hover{transform:translateY(-2px);border-color:var(--ln3)}
.btn:active{transform:translateY(0) scale(.98)}
.btn.p{color:#041820;background:linear-gradient(135deg,var(--a1),var(--a2) 58%,var(--a3));border-color:transparent;box-shadow:0 12px 30px var(--a2g)}
.btn.p:hover{box-shadow:0 18px 40px var(--a2g)}
.btn.a{color:#0d1a02;background:linear-gradient(135deg,var(--ac),var(--a1));border-color:transparent;box-shadow:0 12px 30px var(--acb)}
.btn.d{color:var(--dg);border-color:rgba(255,84,112,.36);background:rgba(255,84,112,.09)}
.btn.sm{padding:9px 14px;font-size:12.5px;min-height:38px;border-radius:11px}
.btn.lg{padding:15px 26px;font-size:15px;min-height:54px;border-radius:15px}
.btn.full{width:100%}
/* ============ 8. MOBILE MENU ============ */
.mnav{position:fixed;inset:0;z-index:110;display:none}
.mnav.on{display:block}
.mnav .sc{position:absolute;inset:0;background:rgba(2,6,12,.76)}
body:not(.lite) .mnav .sc{backdrop-filter:blur(6px)}
.mnav .pn{position:absolute;top:0;bottom:0;right:0;width:min(320px,88vw);display:flex;flex-direction:column;background:linear-gradient(180deg,#0a1728,#050c16);border-left:1px solid var(--ln2);padding:16px 14px calc(20px + env(safe-area-inset-bottom));overflow-y:auto;box-shadow:-24px 0 70px rgba(0,0,0,.6);animation:slideIn .3s var(--ez) both}
@keyframes slideIn{from{transform:translateX(100%)}to{transform:none}}
.mnav .ph{display:flex;align-items:center;justify-content:space-between;gap:10px;margin-bottom:14px;padding-bottom:12px;border-bottom:1px solid var(--ln);flex:0 0 auto}
.mnav .links{display:grid;gap:2px;flex:1}
.mnav a.mi{display:flex;align-items:center;gap:11px;padding:13px 12px;border-radius:12px;color:var(--mu);font-size:14px;font-weight:700;min-height:50px}
.mnav a.mi:hover,.mnav a.mi:active{background:rgba(34,211,238,.12);color:var(--tx)}
.mnav a.mi.on{color:var(--warm);background:linear-gradient(270deg,var(--a1s),transparent);box-shadow:inset -2px 0 0 var(--a1)}
.mnav .mf{margin-top:14px;padding-top:14px;border-top:1px solid var(--ln);display:grid;gap:9px;flex:0 0 auto}
/* ============ 9. HERO ============ */
.hero{padding-top:clamp(34px,5vw,62px);padding-bottom:clamp(40px,6vw,72px)}
.hero .wrap{display:grid;grid-template-columns:minmax(0,1.08fr) minmax(0,.92fr);gap:clamp(24px,4vw,54px);align-items:center}
.hbadge{display:inline-flex;align-items:center;gap:8px;padding:7px 15px;border-radius:99px;font-size:12px;font-weight:800;background:var(--acs);border:1px solid var(--acb);color:var(--ac);margin-bottom:18px}
.hbadge .dt{width:7px;height:7px;flex:0 0 auto;border-radius:50%;background:var(--ac);box-shadow:0 0 0 4px var(--acs);animation:pls 1.9s infinite}
@keyframes pls{50%{box-shadow:0 0 0 9px rgba(163,230,53,0)}}
.hero h1{font-size:clamp(32px,5.6vw,58px);font-weight:900;line-height:1.22;letter-spacing:-1.4px}
.hero h1 em{display:block;font-style:normal;background:linear-gradient(120deg,var(--a1),var(--a2) 45%,var(--a3));-webkit-background-clip:text;background-clip:text;color:transparent}
.hero .lead{margin-top:18px;color:var(--mu);font-size:clamp(14px,1.8vw,17px);max-width:56ch}
.hero .cta{display:flex;gap:12px;flex-wrap:wrap;margin-top:26px}
.hero .trust{display:flex;gap:10px;flex-wrap:wrap;margin-top:22px}
.hero .trust span{display:inline-flex;align-items:center;gap:6px;font-size:11.5px;font-weight:700;color:var(--mu);padding:6px 12px;border-radius:99px;background:rgba(120,180,225,.06);border:1px solid var(--ln)}
.hero .trust .ic{width:14px;height:14px;color:var(--ok)}
.hstats{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:10px;margin-top:30px}
.hstats div{padding:14px 10px;border-radius:14px;background:linear-gradient(160deg,var(--sf2),rgba(11,23,40,.6));border:1px solid var(--ln);text-align:center;min-width:0}
.hstats b{display:block;font-size:clamp(17px,2.4vw,23px);font-weight:900;font-family:Consolas,monospace;line-height:1.3;background:linear-gradient(120deg,var(--a2),var(--ac));-webkit-background-clip:text;background-clip:text;color:transparent;overflow-wrap:anywhere}
.hstats span{display:block;font-size:10.5px;color:var(--mu);margin-top:2px}
.orb{position:relative;width:min(420px,100%);aspect-ratio:1;margin-inline:auto;display:grid;place-items:center}
.orb svg.ring{position:absolute;inset:0;width:100%;height:100%;overflow:visible}
.o-tr{fill:none;stroke:rgba(120,180,225,.12);stroke-width:1.5}
.o-tk{fill:none;stroke:var(--a2b);stroke-width:8;stroke-dasharray:1.5 13;transform-origin:200px 200px;animation:spin 70s linear infinite}
.o-a1{fill:none;stroke:url(#g1);stroke-width:3.5;stroke-linecap:round;stroke-dasharray:150 900;transform-origin:200px 200px;animation:spin 9s linear infinite}
.o-a2{fill:none;stroke:var(--a3b);stroke-width:2;stroke-linecap:round;stroke-dasharray:90 700;transform-origin:200px 200px;animation:spinr 14s linear infinite}
.o-a3{fill:none;stroke:var(--acb);stroke-width:1.6;stroke-dasharray:40 500;transform-origin:200px 200px;animation:spin 20s linear infinite}
@keyframes spin{to{transform:rotate(360deg)}}
@keyframes spinr{to{transform:rotate(-360deg)}}
.o-core{position:relative;z-index:2;width:44%;aspect-ratio:1;border-radius:50%;display:grid;place-items:center;align-content:center;gap:4px;text-align:center;background:radial-gradient(circle at 34% 28%,var(--sf3),#03070d);border:2px solid var(--a1b);box-shadow:inset 0 6px 26px rgba(0,0,0,.75),0 0 var(--glow) var(--a2g);transition:transform var(--mid) var(--ez),border-color var(--mid),box-shadow var(--mid)}
.o-core:hover{transform:scale(1.04)}
.o-core:active{transform:scale(.97)}
.o-core .pi{color:var(--mu);transition:color var(--mid)}
.o-core b{font-size:clamp(13px,1.7vw,16px);font-weight:900}
.o-core span{font-size:10px;color:var(--fa);font-family:Consolas,monospace}
.orb.on .o-core{border-color:rgba(49,214,138,.66);box-shadow:inset 0 6px 26px rgba(0,0,0,.7),0 0 44px rgba(49,214,138,.4)}
.orb.on .o-core .pi,.orb.on .o-core b{color:var(--ok)}
.o-chip{position:absolute;z-index:3;display:flex;align-items:center;gap:7px;padding:8px 13px;border-radius:12px;font-size:11.5px;font-weight:800;background:linear-gradient(150deg,rgba(16,35,56,.96),rgba(8,20,34,.96));border:1px solid var(--ln2);box-shadow:var(--s2);white-space:nowrap;animation:flt 6s var(--ez) infinite alternate}
.o-chip .ic{width:15px;height:15px}
.o-chip.c1{top:6%;right:-2%;color:var(--a2);animation-delay:0s}
.o-chip.c2{bottom:16%;left:-4%;color:var(--ac);animation-delay:1.4s}
.o-chip.c3{bottom:2%;right:12%;color:var(--am);animation-delay:2.6s}
@keyframes flt{to{transform:translateY(-12px)}}
/* ============ 10. MARQUEE ============ */
.strip{position:relative;z-index:2;padding:0;border-block:1px solid var(--ln);background:rgba(8,20,34,.5);overflow:hidden}
.mq{display:flex;width:max-content;animation:mq 34s linear infinite}
.mq:hover{animation-play-state:paused}
@keyframes mq{from{transform:translateX(0)}to{transform:translateX(50%)}}
.mq span{display:inline-flex;align-items:center;gap:9px;padding:15px 26px;font-size:12.5px;font-weight:800;color:var(--mu);white-space:nowrap;font-family:Consolas,monospace}
.mq span .ic{width:15px;height:15px;color:var(--a2)}
/* ============ 11. CARDS / FEATURES ============ */
.card{position:relative;overflow:hidden;background:linear-gradient(168deg,var(--sf),rgba(11,23,40,.72));border:1px solid var(--ln);border-radius:var(--r);padding:22px;box-shadow:var(--s2);transition:transform var(--mid) var(--ez),border-color var(--mid),box-shadow var(--mid)}
.card:hover{transform:translateY(-4px);border-color:var(--ln2);box-shadow:var(--s3)}
.card-h{display:flex;align-items:center;gap:9px;margin-bottom:12px}
.card-h .ic{color:var(--a2)}
.card-h h3{font-size:14.5px;font-weight:800}
.feat::before{content:"";position:absolute;top:-70px;left:-50px;width:190px;height:190px;border-radius:50%;background:var(--fc,#22d3ee);opacity:.13;filter:blur(46px);pointer-events:none;transition:opacity var(--mid)}
.feat:hover::before{opacity:.24}
.feat .fi{position:relative;width:50px;height:50px;border-radius:15px;display:grid;place-items:center;margin-bottom:14px;color:var(--fc,#22d3ee);background:var(--fcs,rgba(34,211,238,.14));border:1px solid var(--fcb,rgba(34,211,238,.3))}
.feat h3{position:relative;font-size:15.5px;font-weight:800;margin-bottom:7px}
.feat p{position:relative;font-size:13px;color:var(--mu);line-height:1.85}
/* ============ 11b. ANDROID APP ============ */
.appwrap{display:grid;grid-template-columns:1.15fr .85fr;gap:calc(var(--gap) + 14px);align-items:center}
.apptxt .kb{display:inline-block;font-size:11px;font-weight:800;letter-spacing:.14em;color:var(--a2);border:1px solid var(--ln2);border-radius:999px;padding:5px 11px;margin-bottom:12px;background:rgba(34,211,238,.06)}
.apptxt h2{font-size:clamp(24px,3.4vw,34px);line-height:1.35;margin-bottom:10px}
.apptxt h2 em{font-style:normal;background:linear-gradient(100deg,var(--a2),var(--a3));-webkit-background-clip:text;background-clip:text;color:transparent}
.apptxt p{color:var(--mu);font-size:13.5px;line-height:1.95;margin-bottom:14px}
.applist{display:grid;gap:9px;margin-bottom:18px}
.applist li{display:flex;align-items:flex-start;gap:9px;font-size:12.8px;color:var(--tx);line-height:1.8}
.applist li svg{color:var(--ac);flex:0 0 auto;margin-top:3px}
.appbtns{display:flex;gap:9px;flex-wrap:wrap;margin-bottom:10px}
.appbtns .btn{min-height:46px}
.appnote{font-size:11px;color:var(--fa);line-height:1.8}
.phone{position:relative;justify-self:center;width:min(270px,78vw);aspect-ratio:9/19;border-radius:38px;border:1px solid var(--ln3);background:linear-gradient(165deg,#0b1728,#04080f 60%);box-shadow:var(--s3),0 0 0 8px rgba(120,180,225,.04);padding:16px 14px;display:flex;flex-direction:column;gap:10px;overflow:hidden}
.phone::before{content:"";position:absolute;top:10px;left:50%;transform:translateX(-50%);width:74px;height:7px;border-radius:99px;background:rgba(120,180,225,.18)}
.phone .pbar{display:flex;align-items:center;justify-content:space-between;font-size:10px;color:var(--fa);margin-top:12px}
.phone .pcard{margin-top:8px;border-radius:18px;border:1px solid var(--ln2);background:rgba(120,180,225,.05);padding:13px}
.phone .pdot{width:44px;height:44px;border-radius:50%;display:grid;place-items:center;margin:8px auto 10px;background:radial-gradient(circle at 30% 25%,rgba(45,212,191,.45),rgba(45,212,191,.10));border:1px solid rgba(45,212,191,.45);color:var(--ac)}
.phone .pstate{text-align:center;font-size:13px;font-weight:800;color:var(--tx)}
.phone .psub{text-align:center;font-size:10px;color:var(--fa);margin-top:3px}
.phone .prow{display:flex;justify-content:space-between;font-size:10.5px;color:var(--mu);padding:5px 0;border-top:1px dashed var(--ln)}
.phone .prow b{color:var(--tx);font-weight:700}
@media(max-width:820px){.appwrap{grid-template-columns:1fr}.phone{display:none}}
/* ============ 12. DOWNLOAD ============ */
.dl{display:grid;grid-template-columns:repeat(auto-fit,minmax(300px,1fr));gap:var(--gap)}
.dlc.android{border-color:rgba(163,230,53,.42);background:linear-gradient(160deg,rgba(163,230,53,.10),rgba(4,8,15,.7))}
.dlc.android .di{background:linear-gradient(140deg,var(--ac),var(--te));color:#0d1a02;box-shadow:0 10px 26px rgba(163,230,53,.28)}
.dlc .alt{display:flex;gap:7px;flex-wrap:wrap}
.dlc .alt a{flex:1 1 auto;display:inline-flex;align-items:center;justify-content:center;gap:6px;padding:9px 10px;border-radius:10px;font-size:11.5px;font-weight:800;border:1px solid var(--ln2);background:rgba(120,180,225,.05);color:var(--mu);min-height:40px}
.dlc .alt a:hover{color:var(--tx);border-color:var(--ln3)}
.dlc .hintline{margin-top:9px;font-size:10.5px;color:var(--fa);line-height:1.8}
.dlc{position:relative;overflow:hidden;padding:26px;border-radius:var(--rl);border:1px solid var(--ln2);background:linear-gradient(160deg,var(--sf2),rgba(4,8,15,.66));box-shadow:var(--s2);display:flex;flex-direction:column}
.dlc.main{border-color:var(--a1b);background:linear-gradient(160deg,var(--a1s),rgba(4,8,15,.7))}
.dlc::after{content:"";position:absolute;top:-80px;left:-60px;width:230px;height:230px;border-radius:50%;background:var(--dc,#22d3ee);opacity:.14;filter:blur(56px);pointer-events:none}
.dlc .top{position:relative;display:flex;align-items:center;gap:13px;margin-bottom:16px}
.dlc .di{width:54px;height:54px;flex:0 0 auto;border-radius:17px;display:grid;place-items:center;color:#041820;background:linear-gradient(140deg,var(--dc,#2dd4bf),var(--a2));box-shadow:0 10px 26px var(--dcs,rgba(45,212,191,.3))}
.dlc h3{font-size:18px;font-weight:900}
.dlc .sub{font-size:12px;color:var(--mu)}
.dlc .badge{position:absolute;top:16px;left:16px;padding:4px 11px;border-radius:99px;font-size:10px;font-weight:900;background:linear-gradient(135deg,var(--am),var(--mg));color:#150406}
.dlc .meta{position:relative;display:grid;gap:7px;margin:0 0 16px}
.dlc .meta div{display:flex;align-items:center;justify-content:space-between;gap:10px;padding:9px 12px;border-radius:11px;background:rgba(4,8,15,.5);border:1px solid var(--ln);font-size:12px;flex-wrap:wrap}
.dlc .meta span{color:var(--mu);flex:0 0 auto}
.dlc .meta b,.dlc .meta code{font-family:Consolas,monospace;font-weight:800;direction:ltr;text-align:left;overflow-wrap:anywhere;flex:1;min-width:0}
.dlc .acts{position:relative;margin-top:auto;display:grid;gap:9px}
.req{display:grid;gap:8px}
.req li{display:flex;gap:9px;font-size:12.5px;color:var(--mu);align-items:flex-start}
.req .ic{width:15px;height:15px;color:var(--ok);margin-top:5px;flex:0 0 auto}
.acc{border:1px solid var(--ln);border-radius:14px;background:rgba(4,8,15,.4);overflow:hidden;margin-top:14px}
.acc summary{padding:13px 16px;cursor:pointer;font-size:13px;font-weight:800;list-style:none;display:flex;align-items:center;gap:9px}
.acc summary::-webkit-details-marker{display:none}
.acc summary::before{content:"+";color:var(--a2);font-weight:900;font-size:16px}
.acc[open] summary::before{content:"−"}
.acc[open] summary{border-bottom:1px solid var(--ln);background:var(--a2s)}
.acc .bd{padding:14px 16px;font-size:12.5px;color:var(--mu);display:grid;gap:9px}
.acc .bd li{display:flex;gap:8px}
.acc .bd li::before{content:"›";color:var(--a2);font-weight:900}
/* ============ 13. STEPS ============ */
.steps{display:grid;grid-template-columns:repeat(auto-fit,minmax(224px,1fr));gap:var(--gap)}
.step{position:relative;overflow:hidden;padding:24px 20px;border-radius:var(--r);background:linear-gradient(160deg,var(--sf2),rgba(11,23,40,.6));border:1px solid var(--ln);transition:transform var(--mid) var(--ez),border-color var(--mid)}
.step:hover{transform:translateY(-4px);border-color:var(--a2b)}
.step::before{content:attr(data-n);position:absolute;top:-22px;left:-6px;font-size:82px;font-weight:900;font-family:Consolas,monospace;color:rgba(120,180,225,.07);line-height:1;pointer-events:none}
.step .sn{position:relative;width:38px;height:38px;border-radius:12px;display:grid;place-items:center;font-weight:900;font-family:Consolas,monospace;color:#041820;background:linear-gradient(140deg,var(--a1),var(--a2));margin-bottom:12px}
.step h3{position:relative;font-size:14.5px;font-weight:800;margin-bottom:6px}
.step p{position:relative;font-size:12.5px;color:var(--mu)}
/* ============ 14. PRICING ============ */
.ptools{display:flex;gap:10px;flex-wrap:wrap;justify-content:center;margin-bottom:22px}
.seg{display:inline-flex;padding:4px;gap:4px;border-radius:13px;background:rgba(4,8,15,.6);border:1px solid var(--ln2);flex-wrap:wrap}
.seg button{padding:9px 16px;border-radius:10px;font-size:12.5px;font-weight:800;color:var(--mu);min-height:38px;transition:all var(--fast)}
.seg button:hover{color:var(--tx)}
.seg button.on{color:#041820;background:linear-gradient(135deg,var(--a1),var(--a2))}
.plans{display:grid;grid-template-columns:repeat(auto-fit,minmax(252px,1fr));gap:var(--gap)}
.plan{position:relative;display:flex;flex-direction:column;overflow:hidden;padding:26px 22px;border-radius:var(--rl);background:linear-gradient(165deg,var(--sf2),rgba(4,8,15,.66));border:1px solid var(--ln2);transition:transform var(--mid) var(--ez),border-color var(--mid),box-shadow var(--mid)}
.plan::before{content:"";position:absolute;top:0;left:0;right:0;height:3px;background:linear-gradient(90deg,var(--a1),var(--a2),var(--a3))}
.plan:hover{transform:translateY(-6px);border-color:var(--a2b);box-shadow:var(--s3)}
.plan.hot{border-color:rgba(255,176,32,.52);box-shadow:0 0 40px rgba(255,176,32,.14)}
.plan .pb{position:absolute;top:16px;left:16px;padding:4px 12px;border-radius:99px;font-size:10px;font-weight:900;background:linear-gradient(135deg,var(--am),var(--mg));color:#150406}
.plan h3{font-size:17px;font-weight:900;margin-bottom:10px;padding-left:74px;min-height:26px}
.plan .vol{font-size:40px;font-weight:900;font-family:Consolas,monospace;line-height:1.1;background:linear-gradient(135deg,var(--a2),var(--ac));-webkit-background-clip:text;background-clip:text;color:transparent}
.plan .vol small{font-size:16px;-webkit-text-fill-color:var(--mu);color:var(--mu)}
.plan .days{display:flex;align-items:center;gap:6px;font-size:12.5px;color:var(--mu);margin-top:4px}
.plan .price{font-size:22px;font-weight:900;color:var(--warm);font-family:Consolas,monospace;margin-top:12px}
.plan .price small{font-size:12px;color:var(--mu);font-weight:700}
.plan .per{font-size:11px;color:var(--fa);font-family:Consolas,monospace}
.plan ul{display:grid;gap:7px;margin:16px 0 20px}
.plan li{display:flex;gap:8px;font-size:12.5px;color:var(--mu);align-items:flex-start}
.plan li .ic{width:15px;height:15px;color:var(--ok);margin-top:5px;flex:0 0 auto}
.plan .btn{margin-top:auto}
.pnote{margin-top:20px;text-align:center;font-size:12.5px;color:var(--mu)}
/* ============ 15. SANCTION ============ */
.san{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1.15fr);gap:var(--gap);align-items:start}
.packs{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px}
.pack{display:inline-flex;align-items:center;gap:7px;padding:9px 14px;border-radius:12px;font-size:12px;font-weight:800;color:var(--mu);border:1px solid var(--ln2);background:rgba(120,180,225,.05);min-height:40px;transition:all var(--fast)}
.pack:hover{color:var(--tx);border-color:var(--ln3)}
.pack.on{color:#041820;background:linear-gradient(135deg,var(--a1),var(--a2));border-color:transparent}
.pack em{font-style:normal;font-size:10px;opacity:.75;font-family:Consolas,monospace}
.sanbox{border:1px solid var(--ln);border-radius:var(--r);background:rgba(4,8,15,.4);overflow:hidden}
.sanbar{display:flex;align-items:center;gap:10px;padding:12px 14px;border-bottom:1px solid var(--ln);flex-wrap:wrap}
.sanbar input{flex:1;min-width:150px;padding:10px 13px;border-radius:11px;background:rgba(4,8,15,.6);border:1px solid var(--ln2);color:var(--tx);outline:none;font-size:13px;min-height:42px}
.sanbar input:focus{border-color:var(--a2);box-shadow:0 0 0 3px var(--a2s)}
.sanbar .cnt{font-size:11px;font-family:Consolas,monospace;color:var(--a2);padding:5px 11px;border-radius:99px;background:var(--a2s);border:1px solid var(--a2b);white-space:nowrap}
.sanlist{max-height:330px;overflow-y:auto;padding:8px;display:grid;gap:5px}
.sanlist div{display:flex;align-items:center;gap:9px;padding:9px 12px;border-radius:10px;background:rgba(120,180,225,.04);font-size:12.5px;font-family:Consolas,monospace;direction:ltr;text-align:left}
.sanlist div .ic{width:14px;height:14px;color:var(--a1);flex:0 0 auto}
.sanlist .more{justify-content:center;text-align:center;color:var(--fa);font-family:inherit;direction:rtl}
/* ============ 16. FAQ ============ */
.faq{display:grid;gap:10px;max-width:860px;margin-inline:auto}
.faq details{border:1px solid var(--ln);border-radius:14px;background:linear-gradient(160deg,var(--sf),rgba(11,23,40,.6));overflow:hidden;transition:border-color var(--fast)}
.faq details[open]{border-color:var(--a2b)}
.faq summary{padding:16px 18px;cursor:pointer;font-size:14px;font-weight:800;list-style:none;display:flex;align-items:center;gap:11px}
.faq summary::-webkit-details-marker{display:none}
.faq summary::before{content:"+";color:var(--a2);font-weight:900;font-size:18px;flex:0 0 auto}
.faq details[open] summary::before{content:"−"}
.faq details[open] summary{border-bottom:1px solid var(--ln);background:var(--a2s)}
.faq .a{padding:16px 18px;font-size:13px;color:var(--mu);line-height:1.95}
/* ============ 17. SUPPORT + FINAL ============ */
.sup{display:grid;grid-template-columns:repeat(auto-fit,minmax(196px,1fr));gap:var(--gap)}
.sup a,.sup div{display:flex;flex-direction:column;align-items:center;gap:8px;padding:24px 16px;border-radius:var(--r);background:linear-gradient(160deg,var(--sf2),rgba(11,23,40,.6));border:1px solid var(--ln);text-align:center;transition:all var(--mid) var(--ez)}
.sup a:hover{transform:translateY(-5px);border-color:var(--a2b);box-shadow:var(--s2)}
.sup .si{width:48px;height:48px;border-radius:15px;display:grid;place-items:center;color:var(--sc,#22d3ee);background:var(--scs,rgba(34,211,238,.14));border:1px solid var(--scb,rgba(34,211,238,.3))}
.sup b{font-size:13.5px;font-weight:800}
.sup span{font-size:11.5px;color:var(--mu);font-family:Consolas,monospace;overflow-wrap:anywhere;max-width:100%}
.final{position:relative;overflow:hidden;margin-top:26px;border-radius:var(--rl);padding:clamp(30px,5vw,54px);text-align:center;background:linear-gradient(150deg,var(--a1s),var(--a3s));border:1px solid var(--a2b);box-shadow:var(--s3)}
.final::after{content:"";position:absolute;top:-120px;left:50%;transform:translateX(-50%);width:420px;height:420px;border-radius:50%;background:radial-gradient(circle,var(--a2s),transparent 68%);pointer-events:none}
.final h2{position:relative;font-size:clamp(22px,3.4vw,32px);font-weight:900;letter-spacing:-.6px}
.final p{position:relative;margin-top:12px;color:var(--mu);font-size:14.5px}
.final .cta{position:relative;display:flex;gap:12px;flex-wrap:wrap;justify-content:center;margin-top:24px}
/* ============ 18. FOOTER ============ */
footer{position:relative;z-index:2;margin-top:20px;padding:clamp(38px,5vw,60px) 0 0;border-top:1px solid var(--ln);background:linear-gradient(180deg,rgba(6,14,25,.6),rgba(3,7,13,.95))}
.fgrid{display:grid;grid-template-columns:1.7fr 1fr 1fr 1fr;gap:clamp(20px,3vw,40px);align-items:start}
.navdl{display:inline-flex!important;align-items:center;gap:6px;color:var(--a1)!important;font-weight:800!important}
.navdl .ic{width:15px;height:15px}
.navdl.dash{color:var(--mu)!important}
.flinks{display:flex;flex-wrap:wrap;gap:7px;margin-top:14px}
.flinks a{display:inline-flex;align-items:center;gap:6px;padding:8px 12px;border-radius:10px;font-size:11.5px;font-weight:800;color:var(--mu);border:1px solid var(--ln);background:rgba(120,180,225,.04);transition:color var(--fast),border-color var(--fast),background var(--fast)}
.flinks a:hover{color:var(--tx);border-color:var(--ln3);background:rgba(120,180,225,.09)}
.flinks a .ic{color:var(--a1)}
.fabout p{margin-top:14px;font-size:13px;color:var(--mu);max-width:42ch}
.fsocial{display:flex;gap:9px;flex-wrap:wrap;margin-top:16px}
.fsocial a{width:40px;height:40px;border-radius:12px;display:grid;place-items:center;color:var(--mu);border:1px solid var(--ln2);background:rgba(120,180,225,.05);transition:all var(--fast)}
.fsocial a:hover{color:var(--a2);border-color:var(--a2b);transform:translateY(-2px)}
.fbadges{display:flex;gap:8px;flex-wrap:wrap;margin-top:16px}
.fbadges span{display:inline-flex;align-items:center;gap:6px;font-size:10.5px;font-weight:800;color:var(--mu);padding:5px 11px;border-radius:99px;background:rgba(120,180,225,.05);border:1px solid var(--ln)}
.fcol h4{font-size:12px;font-weight:900;letter-spacing:1px;color:var(--a2);font-family:Consolas,monospace;margin-bottom:14px}
.fcol ul{display:grid;gap:9px}
.fcol a{font-size:13px;color:var(--mu);transition:color var(--fast)}
.fcol a:hover{color:var(--tx)}
.fbot{margin-top:clamp(26px,4vw,42px);padding:18px 0 calc(18px + env(safe-area-inset-bottom));border-top:1px solid var(--ln);display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;font-size:12px;color:var(--fa)}
.fbot .tools{display:flex;align-items:center;gap:14px;flex-wrap:wrap}
.fbot button,.fbot a{display:inline-flex;align-items:center;gap:7px;color:var(--mu);font-weight:700;font-size:12px}
.fbot button:hover,.fbot a:hover{color:var(--a2)}
/* ============ 19. DRAWER / TOASTS / UTILS ============ */
.dw{position:fixed;inset:0;z-index:130;display:none}
.dw.on{display:block}
.dw .sc{position:absolute;inset:0;background:rgba(2,6,12,.8)}
body:not(.lite) .dw .sc{backdrop-filter:blur(7px)}
.dw{align-items:center;justify-content:center;padding:20px}
.dw.on{display:flex}
.dw .pn{position:relative;top:auto;bottom:auto;left:auto;width:min(560px,100%);max-height:min(88vh,760px);overflow-y:auto;overscroll-behavior:contain;padding:22px 22px 20px;border-radius:26px;background:linear-gradient(165deg,var(--sf2),var(--bg2));border:1px solid var(--ln2);box-shadow:0 40px 100px rgba(0,0,0,.7);animation:dwIn .26s var(--ez) both}
@keyframes dwIn{from{opacity:0;transform:translateY(18px) scale(.97)}to{opacity:1;transform:none}}
.dw .ph{position:sticky;top:-22px;z-index:2;display:flex;align-items:center;justify-content:space-between;gap:10px;padding:4px 0 12px;margin-bottom:12px;border-bottom:1px solid var(--ln);background:linear-gradient(180deg,var(--sf2) 72%,transparent)}
.dw .ph h3{font-size:16px;font-weight:900;color:var(--a2)}
.kv{display:grid;gap:8px}
.kv>div{display:flex;align-items:center;justify-content:space-between;gap:10px;padding:11px 13px;border-radius:12px;background:rgba(4,8,15,.5);border:1px solid var(--ln);font-size:12.5px;flex-wrap:wrap}
.kv>div>span{color:var(--mu);flex:0 0 auto}
.kv>div>b,.kv>div>code{font-family:Consolas,monospace;font-weight:800;text-align:left;flex:1;min-width:0;overflow-wrap:anywhere;direction:ltr}
.note{padding:12px 14px;border-radius:12px;font-size:12.5px;line-height:1.9;background:rgba(4,8,15,.5);border:1px solid var(--ln);color:var(--mu)}
.note.ok{background:rgba(49,214,138,.09);border-color:rgba(49,214,138,.32);color:var(--ok)}
.note.wn{background:rgba(255,176,32,.09);border-color:rgba(255,176,32,.32);color:var(--wn)}
.note code{background:rgba(4,8,15,.6);padding:1px 6px;border-radius:5px;color:var(--a2);overflow-wrap:anywhere}
.brow{display:flex;gap:9px;flex-wrap:wrap;margin-top:14px}
.empty{padding:26px 16px;text-align:center;color:var(--fa);font-size:13px;border:1px dashed var(--ln2);border-radius:14px}
.toasts{position:fixed;bottom:calc(16px + env(safe-area-inset-bottom));right:16px;left:16px;z-index:150;display:flex;flex-direction:column;gap:9px;max-width:min(400px,calc(100vw - 32px));pointer-events:none}
.toast{display:flex;align-items:flex-start;gap:9px;padding:12px 15px;border-radius:13px;font-size:13px;font-weight:700;background:linear-gradient(150deg,var(--ov),var(--bg2));border:1px solid var(--ln2);box-shadow:var(--s2);pointer-events:auto;overflow-wrap:anywhere;animation:tin .3s var(--ez) both}
.toast.ok{border-color:rgba(49,214,138,.5);color:var(--ok)}
.toast.dg{border-color:rgba(255,84,112,.5);color:var(--dg)}
.toast.in{border-color:var(--a2b);color:var(--a2)}
.toast.out{opacity:0;transform:translateY(12px);transition:all .26s}
@keyframes tin{from{opacity:0;transform:translateY(14px)}to{opacity:1;transform:none}}
.ic{width:20px;height:20px;flex:0 0 auto;display:block;fill:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round;pointer-events:none}
.ic16{width:16px;height:16px;stroke-width:2}
.ic24{width:24px;height:24px;stroke-width:1.7}
.ic32{width:32px;height:32px;stroke-width:1.5}
/* ============ 20. RESPONSIVE ============ */
/* ============ FREE SERIAL ============ */
.getserial{display:flex;align-items:center;justify-content:space-between;gap:14px;flex-wrap:wrap;margin-top:20px;padding:16px 18px;border-radius:18px;border:1px solid var(--a1b);background:linear-gradient(135deg,var(--a1s),rgba(8,20,34,.9))}
.gs-i{display:flex;align-items:center;gap:12px;min-width:0}
.gs-i .ic{width:26px;height:26px;flex:0 0 auto;color:var(--a1)}
.gs-i b{display:block;font-size:14px;font-weight:900}
.gs-i span{display:block;font-size:11.5px;color:var(--mu)}
.getserial .btn{flex:0 0 auto;min-height:44px}
.gs-out{flex:1 1 100%;display:flex;align-items:center;gap:10px;flex-wrap:wrap;padding:12px 14px;border-radius:14px;background:rgba(4,8,15,.6);border:1px solid var(--ln2)}
.gs-out code{font-family:Consolas,monospace;font-size:17px;font-weight:900;letter-spacing:2px;color:var(--a2);direction:ltr;flex:1 1 auto;text-align:center}
.gs-out .btn{min-height:40px}
@media(max-width:720px){
  .getserial{padding:14px;border-radius:16px}
  .getserial .btn{flex:1 1 100%;min-height:46px}
  .gs-out code{font-size:15px;letter-spacing:1.4px;flex:1 1 100%}
  .gs-out .btn{flex:1 1 auto}
}
/* ============ ACTIVE PLAN HINT ============ */
.okhint{display:flex;align-items:center;gap:7px;padding:9px 11px;border-radius:11px;border:1px solid rgba(49,214,138,.34);background:rgba(49,214,138,.08);color:var(--ok);font-size:11.5px;line-height:1.7}
.okhint .ic{width:15px;height:15px;flex:0 0 auto}
/* ============ PHONE INPUT ============ */
.gs-form{display:flex;gap:8px;align-items:center;flex-wrap:wrap;flex:0 0 auto}
.gs-form input{flex:1 1 150px;min-height:44px;padding:10px 13px;border-radius:11px;border:1px solid var(--ln2);background:rgba(4,8,15,.6);color:var(--tx);font-family:Consolas,monospace;font-size:15px;outline:none;transition:border-color var(--fast);text-align:center}
.gs-form input:focus{border-color:var(--a2);box-shadow:0 0 0 3px var(--a2s)}
.gs-form .btn{flex:0 0 auto;min-height:44px}
#buyPhone{font-size:16px;letter-spacing:1px;text-align:center}
@media(max-width:720px){
  .gs-form{flex:1 1 100%}
  .gs-form input{flex:1 1 100%;min-height:46px}
  .gs-form .btn{flex:1 1 100%;min-height:46px}
}
/* ============ BUY DRAWER (compact) ============ */
.bsum{display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-bottom:16px}
.bsum>div{padding:11px 12px;border-radius:14px;background:rgba(4,8,15,.55);border:1px solid var(--ln);text-align:center}
.bsum span{display:block;font-size:10.5px;color:var(--fa);margin-bottom:2px}
.bsum b{display:block;font-size:15px;font-weight:900;font-family:Consolas,monospace;color:var(--tx)}
.bsum b small{font-size:9.5px;color:var(--mu);font-weight:700;margin-inline-start:2px}
.bsum .hi{border-color:var(--a2b);background:var(--a2s)}
.bsum .hi b{color:var(--a2)}
.bstp{display:flex;align-items:center;gap:9px;margin:16px 0 9px}
.bstp .bn{width:22px;height:22px;flex:0 0 auto;border-radius:50%;display:grid;place-items:center;font-size:11px;font-weight:900;color:#041820;background:linear-gradient(135deg,var(--a1),var(--a2))}
.bstp b{font-size:13px;font-weight:900}
.srow{display:flex;gap:8px;flex-wrap:wrap}
.srow input{flex:1 1 190px;min-height:46px;padding:11px 13px;border-radius:12px;border:1px solid var(--ln2);background:rgba(4,8,15,.6);color:var(--tx);font-family:Consolas,monospace;letter-spacing:1.4px;outline:none;transition:border-color var(--fast)}
.srow input:focus{border-color:var(--a2)}
.srow .btn{flex:0 0 auto}
.hint{font-size:11px;color:var(--fa);margin-top:7px;line-height:1.7}
.cardrow{display:flex;align-items:center;gap:9px;padding:11px 13px;border-radius:12px;background:rgba(4,8,15,.5);border:1px solid var(--ln);margin-bottom:7px;font-size:12.5px}
.cardrow>span{color:var(--mu);flex:0 0 auto}
.cardrow>code,.cardrow>b{flex:1;min-width:0;font-family:Consolas,monospace;font-weight:800;direction:ltr;text-align:left;overflow-wrap:anywhere}
.icbtn{width:32px;height:32px;flex:0 0 auto;display:grid;place-items:center;border-radius:9px;border:1px solid var(--ln2);background:rgba(4,8,15,.5);color:var(--mu);transition:all var(--fast)}
.icbtn:hover{color:var(--a2);border-color:var(--a2b)}
.drop{display:flex;align-items:center;justify-content:center;gap:9px;padding:18px 14px;border-radius:14px;border:1.5px dashed var(--ln2);background:rgba(4,8,15,.4);color:var(--mu);font-size:12.5px;font-weight:700;cursor:pointer;transition:all var(--fast);text-align:center}
.drop:hover{border-color:var(--a2b);color:var(--tx);background:var(--a2s)}
.drop.has{border-style:solid;border-color:var(--ok);color:var(--ok);background:rgba(49,214,138,.07)}
.drop .ic{width:22px;height:22px;flex:0 0 auto}
.okbox{display:flex;align-items:center;gap:11px;padding:14px;border-radius:16px;background:rgba(49,214,138,.08);border:1px solid rgba(49,214,138,.34);margin-bottom:14px}
.okbox .okic{width:38px;height:38px;flex:0 0 auto;border-radius:50%;display:grid;place-items:center;background:rgba(49,214,138,.16);color:var(--ok)}
.okbox b{display:block;font-size:13.5px;font-weight:900;color:var(--ok)}
.okbox span{display:block;font-size:11.5px;color:var(--mu)}
.codebox{padding:14px;border-radius:16px;border:1px solid var(--a2b);background:var(--a2s)}
.codebox>span{display:block;font-size:10.5px;color:var(--mu);margin-bottom:6px}
.coderow{display:flex;align-items:center;gap:9px;flex-wrap:wrap}
.coderow code{flex:1 1 120px;font-family:Consolas,monospace;font-size:19px;font-weight:900;letter-spacing:2.5px;color:var(--a2);direction:ltr;text-align:center}
.coderow .btn{flex:0 0 auto}
/* ============ CALCULATOR + TRACK ============ */
.calc{margin-top:28px;border-radius:var(--rl);border:1px solid var(--ln2);background:linear-gradient(165deg,rgba(16,35,56,.9),rgba(8,20,34,.92));overflow:hidden;position:relative}
.calc::before{content:"";position:absolute;inset:0 0 auto;height:2px;background:linear-gradient(90deg,transparent,var(--a1),var(--a2),var(--a3),transparent)}
.calc-h{padding:24px 24px 0}
.calc-h .kb{display:inline-block;font-size:9.5px;font-weight:900;letter-spacing:1.6px;color:var(--a2);padding:3px 10px;border-radius:99px;border:1px solid var(--a2b);background:var(--a2s);margin-bottom:10px}
.calc-h h3{font-size:19px;font-weight:900;margin-bottom:4px}
.calc-h p{font-size:12.5px;color:var(--mu)}
.calc-b{display:grid;grid-template-columns:minmax(0,1.55fr) minmax(0,1fr);gap:22px;padding:20px 24px 24px;align-items:center}
.calc-in label{display:block;font-size:11.5px;font-weight:800;color:var(--mu);margin-bottom:10px}
.calc-row{display:flex;align-items:center;gap:12px}
.stepbtn{width:44px;height:44px;flex:0 0 auto;border-radius:12px;border:1px solid var(--ln2);background:rgba(4,8,15,.55);color:var(--tx);font-size:20px;font-weight:900;display:grid;place-items:center;transition:all var(--fast)}
.stepbtn:hover{border-color:var(--a2b);color:var(--a2);transform:translateY(-1px)}
.stepbtn:active{transform:scale(.95)}
#calcGb{-webkit-appearance:none;appearance:none;flex:1;height:6px;border-radius:99px;background:linear-gradient(90deg,var(--a1),var(--a2)) no-repeat,rgba(120,180,225,.14);background-size:var(--fill,50%) 100%;outline:none;cursor:pointer}
#calcGb::-webkit-slider-thumb{-webkit-appearance:none;width:24px;height:24px;border-radius:50%;background:#fff;border:4px solid var(--a2);box-shadow:0 4px 14px rgba(34,211,238,.5);cursor:grab}
#calcGb::-moz-range-thumb{width:20px;height:20px;border-radius:50%;background:#fff;border:4px solid var(--a2);box-shadow:0 4px 14px rgba(34,211,238,.5);cursor:grab}
.calc-chips{display:flex;flex-wrap:wrap;gap:7px;margin-top:14px}
.calc-chips button{padding:7px 13px;border-radius:99px;border:1px solid var(--ln2);background:rgba(4,8,15,.5);font-size:11.5px;font-weight:800;color:var(--mu);transition:all var(--fast);min-height:34px}
.calc-chips button:hover{color:var(--tx);border-color:var(--ln3)}
.calc-chips button.on{color:#041820;background:linear-gradient(135deg,var(--a1),var(--a2));border-color:transparent}
.calc-out{text-align:center;padding:18px 16px;border-radius:18px;border:1px solid var(--ln2);background:rgba(4,8,15,.5)}
.calc-v{font-family:Consolas,monospace;font-size:40px;font-weight:900;line-height:1.05;background:linear-gradient(135deg,var(--a2),var(--ac));-webkit-background-clip:text;background-clip:text;-webkit-text-fill-color:transparent}
.calc-v small{font-size:15px;-webkit-text-fill-color:var(--mu);color:var(--mu);margin-inline-start:3px}
.calc-p{font-family:Consolas,monospace;font-size:20px;font-weight:900;color:var(--warm);margin-top:6px}
.calc-p small{font-size:11px;color:var(--mu);font-weight:700;margin-inline-start:3px}
.calc-per{font-size:11px;color:var(--fa);font-family:Consolas,monospace;margin-bottom:14px;min-height:16px}
.track{margin-top:18px;border-radius:var(--rl);border:1px solid var(--ln);background:rgba(8,20,34,.6);overflow:hidden}
.track-h{display:flex;align-items:center;gap:12px;padding:16px 20px 0}
.track-h .ic{width:22px;height:22px;color:var(--a2);flex:0 0 auto}
.track-h b{display:block;font-size:14px;font-weight:900}
.track-h span{display:block;font-size:11.5px;color:var(--mu)}
.track-b{display:flex;gap:9px;padding:14px 20px 20px;flex-wrap:wrap}
.track-b input{flex:1 1 200px;min-height:46px;padding:11px 14px;border-radius:12px;border:1px solid var(--ln2);background:rgba(4,8,15,.6);color:var(--tx);font-family:Consolas,monospace;letter-spacing:1.5px;outline:none;transition:border-color var(--fast)}
.track-b input:focus{border-color:var(--a2)}
#trackOut:empty{display:none}
#trackOut{padding:0 20px 20px}
.order-done{padding:16px;border-radius:14px;border:1px solid var(--rgba,var(--a2b));background:rgba(34,211,238,.06)}
/* ---- buy form ---- */
.field{display:block;margin-top:14px}
.field>span{display:block;font-size:11.5px;font-weight:800;color:var(--mu);margin-bottom:7px}
.field input{width:100%;min-height:48px;padding:12px 14px;border-radius:12px;border:1px solid var(--ln2);background:rgba(4,8,15,.6);color:var(--tx);font-family:Consolas,monospace;letter-spacing:1.4px;outline:none;transition:border-color var(--fast),box-shadow var(--fast)}
.field input:focus{border-color:var(--a2);box-shadow:0 0 0 3px var(--a2s)}
.field input::placeholder{letter-spacing:1px;color:var(--fa)}
.buyfeat{display:grid;gap:7px;margin:14px 0 0;padding:14px;border-radius:12px;border:1px solid var(--ln);background:rgba(4,8,15,.4)}
.buyfeat li{display:flex;gap:8px;font-size:12.5px;color:var(--mu);align-items:flex-start}
.buyfeat li .ic{width:15px;height:15px;color:var(--ok);margin-top:5px;flex:0 0 auto}
.note.dg{background:rgba(255,84,112,.09);border-color:rgba(255,84,112,.34);color:#ff9fae}
.brow{display:flex;gap:9px;flex-wrap:wrap;margin-top:12px}
.brow .btn{flex:1 1 auto}
/* ---- sticky mobile buy bar ---- */
.stickybuy{display:none}
@media(max-width:720px){
  .stickybuy{position:fixed;left:0;right:0;bottom:0;z-index:90;display:flex;align-items:center;justify-content:space-between;gap:10px;padding:10px 14px calc(10px + env(safe-area-inset-bottom));background:linear-gradient(180deg,rgba(8,20,34,.96),rgba(4,8,15,.995));border-top:1px solid var(--ln2);backdrop-filter:blur(14px);box-shadow:0 -10px 30px rgba(0,0,0,.45);transform:translateY(110%);transition:transform .32s var(--ez)}
  .stickybuy.show{transform:none}
  .stickybuy[hidden]{display:none!important}
  .stickybuy .sb-i{min-width:0}
  .stickybuy .sb-i b{display:block;font-size:13px;font-weight:900}
  .stickybuy .sb-i span{display:block;font-size:11px;color:var(--mu)}
  .stickybuy .btn{min-height:44px;padding:10px 16px;font-size:13px;flex:0 0 auto}
  body{padding-bottom:64px}
}
@media(max-width:900px){.calc-b{grid-template-columns:1fr;gap:18px}.calc-out{order:-1}}
@media(max-width:720px){
  .calc{margin-top:20px;border-radius:18px}
  .calc-h{padding:18px 16px 0}
  .calc-h h3{font-size:16.5px}
  .calc-b{padding:16px 16px 18px}
  .calc-v{font-size:34px}
  .calc-chips button{flex:1 1 auto;padding:7px 10px}
  .stepbtn{width:46px;height:46px}
  #calcGb{height:8px}
  .track-h{padding:14px 15px 0}
  .track-b{padding:12px 15px 16px}
  .track-b input,.track-b .btn{flex:1 1 100%}
  .track-b .btn{min-height:46px}
  #trackOut{padding:0 15px 16px}
}
/* رندر تنبل بخش‌ها در پایین صفحه (روانی اسکرول) */
main>section:not(#home){content-visibility:auto;contain-intrinsic-size:1px 760px}
@media(max-width:1180px){
.nav{display:none}
.burger{display:grid}
.hero .wrap{grid-template-columns:1fr}
.orb{order:-1;width:min(330px,80%)}
.san{grid-template-columns:1fr}
.fgrid{grid-template-columns:1fr 1fr}
.fabout{grid-column:1/-1}
}
@media(max-width:720px){
:root{--hd:64px;--gap:13px}
section{padding:40px 0}
.wrap{padding-left:14px;padding-right:14px}
.hero h1{font-size:clamp(26px,8vw,38px)}
.sh h2{font-size:clamp(20px,5.6vw,28px)}
.plan{padding:22px 18px;border-radius:18px}
.plan:hover{transform:none}
.plan .vol{font-size:34px}
@media(max-width:720px){
  .dw{align-items:flex-end;justify-content:center;padding:0}
  .dw .pn{width:100%;max-height:90vh;border-radius:22px 22px 0 0;border-bottom:0;padding:14px 16px calc(18px + env(safe-area-inset-bottom));animation:dwUp .28s var(--ez) both}
  .dw .ph{top:-14px;padding-top:6px;margin-bottom:10px}
}
@keyframes dwUp{from{transform:translateY(100%)}to{transform:none}}
.btn,.seg button,.plan .btn{min-height:46px}
input,select,textarea{font-size:16px}
.grain{display:none}
.fx i{filter:blur(70px)}
body{font-size:calc(14px * var(--fs))}
section{padding:44px 0}
.hstats{grid-template-columns:repeat(2,minmax(0,1fr))}
.hero .cta .btn{flex:1 1 100%}
.g2,.g3,.dl,.plans,.steps,.sup{grid-template-columns:1fr}
  .dlc{padding:20px 17px;border-radius:20px}
  .dlc .di{width:46px;height:46px;border-radius:14px}
  .dlc h3{font-size:16px}
  .dlc .meta div{padding:8px 10px;font-size:11.5px}
  #dlTabs{width:100%}
  #dlTabs button{flex:1;padding:10px 8px;font-size:12.5px}
  .flinks a{flex:1 1 auto;justify-content:center;min-height:40px}
  .navdl{display:none!important}
.fgrid{grid-template-columns:1fr}
.fbot{justify-content:center;text-align:center}

.o-chip{font-size:10.5px;padding:6px 10px}
.o-chip.c1{right:-4px}
.o-chip.c2{left:-4px}
.plan h3{padding-left:64px}
}
@media(max-width:420px){
.hero h1{letter-spacing:-.8px}
.btn.lg{padding:13px 18px;font-size:14px}
.logo span{display:none}
.seg{width:100%}
.seg button{flex:1;padding:9px 8px;font-size:11.5px}
}
</style>
</head>
<body>

<a class="skip" href="#main">پرش به محتوا</a>

<svg xmlns="http://www.w3.org/2000/svg" style="display:none" aria-hidden="true">
<symbol id="i-bolt" viewBox="0 0 24 24"><path d="M13.5 2 4 14h6l-1.5 8L19 10h-6z"/></symbol>
<symbol id="i-shield" viewBox="0 0 24 24"><path d="M12 21s7.5-4 7.5-9.5V5.5L12 3 4.5 5.5v6C4.5 17 12 21 12 21z"/><path d="M9 12l2 2 4-4"/></symbol>
<symbol id="i-down" viewBox="0 0 24 24"><path d="M12 3.5v12M7.5 11l4.5 4.5 4.5-4.5M4.5 20.5h15"/></symbol>
<symbol id="i-win" viewBox="0 0 24 24"><path d="M3.5 6.2 10.5 5v6.2H3.5zM12.5 4.7 20.5 3.5v7.7h-8zM3.5 12.8h7V19l-7-1.2zM12.5 12.8h8v7.7l-8-1.2z"/></symbol>
<symbol id="i-box" viewBox="0 0 24 24"><path d="M20.5 8.5 12 4 3.5 8.5v7L12 20l8.5-4.5z"/><path d="M3.5 8.5 12 13l8.5-4.5M12 13v7"/></symbol>
<symbol id="i-globe" viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c2.5 2.6 2.5 15.4 0 18M12 3c-2.5 2.6-2.5 15.4 0 18"/></symbol>
<symbol id="i-route" viewBox="0 0 24 24"><circle cx="6" cy="6" r="2.5"/><circle cx="18" cy="18" r="2.5"/><path d="M6 8.5v5a4 4 0 0 0 4 4h5.5M13 6h5M15.5 3.5 18 6l-2.5 2.5"/></symbol>
<symbol id="i-game" viewBox="0 0 24 24"><path d="M7 12h4M9 10v4M15.5 11.5h.01M18 13.5h.01"/><rect x="2.5" y="7" width="19" height="10.5" rx="5"/></symbol>
<symbol id="i-lock" viewBox="0 0 24 24"><rect x="4.5" y="10.5" width="15" height="10" rx="2.5"/><path d="M8 10.5V7.5a4 4 0 0 1 8 0v3"/></symbol>
<symbol id="i-key" viewBox="0 0 24 24"><circle cx="8" cy="12" r="3.5"/><path d="M11.5 12H21M17 12v3M19.5 12v2.5"/></symbol>
<symbol id="i-gauge" viewBox="0 0 24 24"><path d="M4 18a9 9 0 1 1 16 0M12 14.5 16 10"/><circle cx="12" cy="15.4" r="1.6"/></symbol>
<symbol id="i-tool" viewBox="0 0 24 24"><path d="M14.5 6.5a4 4 0 0 0 5 5l-8 8a3 3 0 0 1-4-4l8-8a4 4 0 0 0-1-1z"/></symbol>
<symbol id="i-cloud" viewBox="0 0 24 24"><path d="M7 18.5h10a4 4 0 0 0 .5-7.97A6 6 0 0 0 6.1 9.6A4.45 4.45 0 0 0 7 18.5z"/></symbol>
<symbol id="i-check" viewBox="0 0 24 24"><path d="M4.5 12.5 9.5 17.5 19.5 6.5"/></symbol>
<symbol id="i-x" viewBox="0 0 24 24"><path d="M6 6l12 12M18 6 6 18"/></symbol>
<symbol id="i-menu" viewBox="0 0 24 24"><path d="M4 7h16M4 12h16M4 17h16"/></symbol>
<symbol id="i-copy" viewBox="0 0 24 24"><rect x="9" y="9" width="11" height="11" rx="2"/><path d="M15 9V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v7a2 2 0 0 0 2 2h3"/></symbol>
<symbol id="i-cart" viewBox="0 0 24 24"><circle cx="9.5" cy="19" r="1.6"/><circle cx="17" cy="19" r="1.6"/><path d="M3 4h2.2l2.4 10.5h10.6L20.5 7H6"/></symbol>
<symbol id="i-send" viewBox="0 0 24 24"><path d="M21 3 10.5 13.5M21 3l-6.8 18-3.7-7.5L3 9.8z"/></symbol>
<symbol id="i-mail" viewBox="0 0 24 24"><rect x="3" y="5.5" width="18" height="13" rx="2"/><path d="M3.5 7 12 13l8.5-6"/></symbol>
<symbol id="i-chat" viewBox="0 0 24 24"><path d="M20.5 12a8 8 0 0 1-11.6 7.1L3.5 20.5l1.4-5.4A8 8 0 1 1 20.5 12z"/></symbol>
<symbol id="i-clock" viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><path d="M12 7.5V12l3.5 2"/></symbol>
<symbol id="i-cpu" viewBox="0 0 24 24"><rect x="7" y="7" width="10" height="10" rx="2"/><path d="M10 3v4M14 3v4M10 17v4M14 17v4M3 10h4M3 14h4M17 10h4M17 14h4"/></symbol>
<symbol id="i-up" viewBox="0 0 24 24"><path d="M12 20V5M6.5 10.5 12 5l5.5 5.5"/></symbol>
<symbol id="i-star" viewBox="0 0 24 24"><path d="M12 3.5l2.7 5.6 6.1.85-4.4 4.3 1.05 6.1L12 17.5l-5.45 2.85L7.6 14.25 3.2 9.95l6.1-.85z"/></symbol>
<symbol id="i-power" viewBox="0 0 24 24"><path d="M12 3.5v8M7.2 6.4a7.5 7.5 0 1 0 9.6 0"/></symbol>
<symbol id="i-eye" viewBox="0 0 24 24"><path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z"/><circle cx="12" cy="12" r="3"/></symbol>
<symbol id="i-server" viewBox="0 0 24 24"><rect x="3" y="4" width="18" height="7" rx="2"/><rect x="3" y="13" width="18" height="7" rx="2"/><path d="M7 7.5h.01M7 16.5h.01"/></symbol>
<symbol id="i-link" viewBox="0 0 24 24"><path d="M10 13.5a4 4 0 0 0 5.66 0l2.5-2.5a4 4 0 0 0-5.66-5.66l-1 1"/><path d="M14 10.5a4 4 0 0 0-5.66 0l-2.5 2.5a4 4 0 0 0 5.66 5.66l1-1"/></symbol>
<symbol id="i-phone" viewBox="0 0 24 24"><rect x="6" y="2.5" width="12" height="19" rx="3"/><path d="M10.5 18.5h3"/></symbol>
<symbol id="i-dash" viewBox="0 0 24 24"><rect x="3" y="3" width="7.5" height="7.5" rx="2"/><rect x="13.5" y="3" width="7.5" height="7.5" rx="2"/><rect x="3" y="13.5" width="7.5" height="7.5" rx="2"/><rect x="13.5" y="13.5" width="7.5" height="7.5" rx="2"/></symbol>
<symbol id="i-help" viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><path d="M9.5 9.2a2.6 2.6 0 0 1 5 .9c0 1.8-2.5 2-2.5 3.6"/><path d="M12 17.2h.01"/></symbol>
<symbol id="i-privacy" viewBox="0 0 24 24"><path d="M12 3 4.5 6v6c0 4.6 3.2 7.7 7.5 9 4.3-1.3 7.5-4.4 7.5-9V6z"/><path d="M9.2 12h5.6"/></symbol>
<symbol id="i-terms" viewBox="0 0 24 24"><path d="M6 3.5h8.5L19 8v12.5H6z"/><path d="M14 3.5V8h4.5M9 12h6M9 15.5h6"/></symbol>
<symbol id="i-sparkle" viewBox="0 0 24 24"><path d="M11 3l1.7 4.4L17 9l-4.3 1.6L11 15l-1.7-4.4L5 9l4.3-1.6z"/><path d="M18 15l.8 1.9 1.9.8-1.9.8-.8 1.9-.8-1.9-1.9-.8 1.9-.8z"/></symbol>
</svg>

<div class="fx"><i class="a"></i><i class="b"></i><i class="c"></i></div>
<div class="grain"></div>
<div class="prog"><i id="prog"></i></div>

<header class="hdr" id="hdr">
  <div class="wrap">
    <a class="logo" href="#home"><span class="m">NG</span><span><b id="brandName">NetGozar</b><span id="brandTag">SECURE TUNNEL</span></span></a>
    <nav class="nav" id="nav" aria-label="ناوبری اصلی"></nav>
    <div class="hact">
      <a class="btn sm p" id="hdrCta" href="#download"><svg class="ic ic16"><use href="#i-down"/></svg> دانلود رایگان</a>
      <button class="burger" id="burger" type="button" aria-label="منو" aria-expanded="false"><svg class="ic"><use href="#i-menu"/></svg></button>
    </div>
  </div>
</header>

<div class="mnav" id="mnav">
  <div class="sc" data-close="1"></div>
  <div class="pn">
    <div class="ph"><a class="logo" href="#home" data-close="1"><span class="m">NG</span><span><b>NetGozar</b><span>MENU</span></span></a><button class="btn sm d" data-close="1" type="button" aria-label="بستن"><svg class="ic ic16"><use href="#i-x"/></svg></button></div>
    <div class="links" id="mnavLinks"></div>
    <div class="mf">
      <a class="btn p full" href="#download" data-close="1"><svg class="ic ic16"><use href="#i-down"/></svg> دانلود رایگان</a>
      <a class="btn full" href="#pricing" data-close="1"><svg class="ic ic16"><use href="#i-cart"/></svg> خرید اشتراک</a>
      <a class="btn full" href="#download" data-close="1" id="mnavAndroid"><svg class="ic ic16"><use href="#i-phone"/></svg> دانلود اندروید</a>
    </div>
  </div>
</div>

<main id="main">
  <section id="home" class="hero">
    <div class="wrap">
      <div>
        <div class="hbadge" id="heroBadge"><span class="dt"></span><span>نسخهٔ جدید منتشر شد</span></div>
        <h1 id="heroTitle">اینترنت آزاد،<em>بدون مرز</em></h1>
        <p class="lead" id="heroSub">تحریم‌شکن هوشمند ویندوز با هستهٔ Xray، DNS امن، مسیریابی هوشمند ایرانی و بهینه‌ساز بازی — فقط یک کلیک تا اتصال.</p>
        <div class="cta">
          <a class="btn p lg" id="cta1" href="#download"><svg class="ic"><use href="#i-down"/></svg> دانلود رایگان ویندوز</a>
          <a class="btn lg" id="cta2" href="#pricing"><svg class="ic"><use href="#i-cart"/></svg> خرید اشتراک</a>
        </div>
        <div class="trust" id="trust"></div>
        <div class="hstats" id="hstats"></div>
      </div>
      <div class="orb" id="orb">
        <svg class="ring" viewBox="0 0 400 400" aria-hidden="true">
          <defs><linearGradient id="g1" x1="0" y1="0" x2="1" y2="1"><stop offset="0%" stop-color="#2dd4bf" id="gs1"/><stop offset="55%" stop-color="#22d3ee" id="gs2"/><stop offset="100%" stop-color="#a879ff" id="gs3"/></linearGradient></defs>
          <circle class="o-tr" cx="200" cy="200" r="176"/>
          <circle class="o-tk" cx="200" cy="200" r="176"/>
          <circle class="o-a1" cx="200" cy="200" r="176"/>
          <circle class="o-a2" cx="200" cy="200" r="146"/>
          <circle class="o-a3" cx="200" cy="200" r="118"/>
          <circle class="o-tr" cx="200" cy="200" r="118"/>
        </svg>
        <button class="o-core" id="orbBtn" type="button" aria-label="نمایش اتصال">
          <span class="pi"><svg class="ic ic32"><use href="#i-power"/></svg></span>
          <b id="orbState">آماده</b>
          <span id="orbMs">— ms</span>
        </button>
        <div class="o-chip c1"><svg class="ic"><use href="#i-shield"/></svg> رمزنگاری فعال</div>
        <div class="o-chip c2"><svg class="ic"><use href="#i-game"/></svg> پینگ بازی ۳۲ms</div>
        <div class="o-chip c3"><svg class="ic"><use href="#i-globe"/></svg> IP هلند</div>
      </div>
    </div>
  </section>

  <div class="strip" id="strip"><div class="mq" id="mq"></div></div>

  <section id="app" class="reveal">
    <div class="wrap appwrap">
      <div class="apptxt">
        <span class="kb">ANDROID APP</span>
        <h2>NetGozar روی <em>گوشی</em> هم هست</h2>
        <p>همان اتصال امن ویندوز، این بار داخل جیب شما: یک دکمه برای وصل شدن، انتخاب سریع‌ترین سرور، ویجت صفحهٔ خانه و حالت بدون سرور برای باز کردن سایت‌های تحریمی.</p>
        <ul class="applist" id="appList"></ul>
        <div class="appbtns" id="appBtns"></div>
        <div class="appnote" id="appNote">فایل APK را نصب کن؛ حساب و اشتراک لازم نیست — لینک سرورت را اضافه کن و وصل شو.</div>
      </div>
      <div class="phone" aria-hidden="true">
        <div class="pbar"><span>NetGozar</span><span>●</span></div>
        <div class="pcard">
          <div class="pdot"><svg class="ic ic24"><use href="#i-power"/></svg></div>
          <div class="pstate">وصل</div>
          <div class="psub">IP تونل · 🇳🇱 هلند</div>
        </div>
        <div class="pcard">
          <div class="prow"><span>سرور انتخابی</span><b>NL-01</b></div>
          <div class="prow"><span>پینگ</span><b>۴۲ ms</b></div>
          <div class="prow"><span>پایداری</span><b>۹۶ / ۱۰۰</b></div>
        </div>
        <div class="pcard">
          <div class="prow"><span>دانلود</span><b>۱۲٫۴ MB/s</b></div>
          <div class="prow"><span>آپلود</span><b>۳٫۱ MB/s</b></div>
        </div>
      </div>
    </div>
  </section>

  <section id="download" class="reveal">
    <div class="wrap">
      <div class="sh"><span class="kb">01 · DOWNLOAD</span><h2 id="dlTitle">دانلود <em>NetGozar</em> برای ویندوز</h2><p id="dlSub">نصب‌کنندهٔ رسمی یا نسخهٔ پرتابل — بدون نیاز به دانش فنی، هستهٔ Xray خودکار دریافت می‌شود.</p></div>
      <div class="seg" id="dlTabs" role="tablist" aria-label="انتخاب سیستم">
        <button type="button" data-dl="win" class="on" role="tab" aria-selected="true">ویندوز</button>
        <button type="button" data-dl="android" role="tab" aria-selected="false">اندروید</button>
      </div>
      <div class="dl" id="dlCards"></div>
      <div class="grid g2" style="margin-top:16px">
        <div class="card"><div class="card-h"><svg class="ic"><use href="#i-check"/></svg><h3>پیش‌نیازها</h3></div><ul class="req" id="dlReq"></ul></div>
        <div class="card"><div class="card-h"><svg class="ic" style="color:var(--ac)"><use href="#i-cpu"/></svg><h3>هستهٔ Xray</h3></div><div class="note" id="coreNote">هسته به‌صورت خودکار از سرور دریافت و با SHA256 تأیید می‌شود.</div><details class="acc" id="changelog"><summary>تغییرات آخرین نسخه</summary><div class="bd"><ul id="clList"></ul></div></details></div>
      </div>
    </div>
  </section>

  <section id="features" class="reveal">
    <div class="wrap">
      <div class="sh"><span class="kb">02 · FEATURES</span><h2>هرچه برای <em>اتصال امن</em> لازم است</h2><p>از مسیریابی هوشمند تا حالت بازی — همه‌چیز داخل یک برنامهٔ سبک فارسی.</p></div>
      <div class="grid g3" id="featGrid"></div>
    </div>
  </section>

  <section id="how" class="reveal">
    <div class="wrap">
      <div class="sh"><span class="kb">03 · HOW IT WORKS</span><h2>در <em>چهار قدم</em> متصل شوید</h2><p>از دانلود تا اولین اتصال، کمتر از دو دقیقه.</p></div>
      <div class="steps" id="stepGrid"></div>
    </div>
  </section>

  <section id="pricing" class="reveal">
    <div class="wrap">
      <div class="sh"><span class="kb">04 · PRICING</span><h2 id="prTitle">خرید <em>اشتراک تحریم‌شکن</em></h2><p id="prSub">پرداخت کارت‌به‌کارت، فعال‌سازی سریع، بدون تمدید خودکار.</p></div>
      <div class="ptools"><div class="seg" id="prSort"><button data-s="default" class="on" type="button">پیشنهادی</button><button data-s="cheap" type="button">ارزان‌ترین</button><button data-s="big" type="button">بیشترین حجم</button><button data-s="per" type="button">بهترین نرخ گیگ</button></div></div>
      <div class="plans" id="planGrid"></div>

      <!-- سریال رایگان بدون ربات -->
      <div class="getserial" id="getSerial">
        <div class="gs-i">
          <svg class="ic"><use href="#i-key"/></svg>
          <div>
            <b>سریال نداری؟ همین‌جا بگیر</b>
            <span>بدون ربات، بدون ثبت‌نام — سریال رایگان همان لحظه ساخته می‌شود.</span>
          </div>
        </div>
        <div class="gs-form">
          <input id="gsPhone" type="tel" dir="ltr" inputmode="tel" placeholder="۰۹۱۲۳۴۵۶۷۸۹" autocomplete="tel" aria-label="شماره موبایل">
          <button class="btn p" type="button" id="gsBtn">دریافت سریال رایگان</button>
        </div>
        <div class="gs-out" id="gsOut" hidden></div>
      </div>

      <!-- خرید حجم دلخواه -->
      <div class="calc" id="calcBox">
        <div class="calc-h">
          <span class="kb">CUSTOM VOLUME</span>
          <h3>حجم دلخواه بخر</h3>
          <p>هر مقدار گگی که لازم داری؛ بدون پلن ثابت و بدون هزینهٔ اضافه.</p>
        </div>
        <div class="calc-b">
          <div class="calc-in">
            <label for="calcGb">حجم (گیگابایت)</label>
            <div class="calc-row">
              <button type="button" class="stepbtn" data-gb="-5" aria-label="کم کردن">−</button>
              <input id="calcGb" type="range" min="1" max="100" step="1" value="10" aria-label="حجم">
              <button type="button" class="stepbtn" data-gb="5" aria-label="زیاد کردن">+</button>
            </div>
            <div class="calc-chips" id="calcChips"></div>
          </div>
          <div class="calc-out">
            <div class="calc-v"><b id="calcValue">۱۰</b><small>GB</small></div>
            <div class="calc-p"><span id="calcPrice">—</span><small>تومان</small></div>
            <div class="calc-per" id="calcPer"></div>
            <button class="btn p full" type="button" id="calcBuy">خرید این حجم</button>
          </div>
        </div>
      </div>

      <div class="track">
        <div class="track-h">
          <svg class="ic"><use href="#i-eye"/></svg>
          <div><b>پیگیری سفارش</b><span>کد پیگیری‌ای که بعد از ثبت گرفتی را وارد کن.</span></div>
        </div>
        <div class="track-b">
          <input id="trackInput" placeholder="کد پیگیری، شماره موبایل یا سریال" dir="ltr" autocomplete="off">
          <button class="btn" type="button" id="trackBtn">بررسی وضعیت</button>
        </div>
        <div id="trackOut"></div>
      </div>

      <p class="pnote" id="prNote"></p>
    </div>
  </section>

  <section id="sanction" class="reveal">
    <div class="wrap">
      <div class="sh"><span class="kb">05 · SMART ROUTING</span><h2>سایت‌های تحریمی که <em>خودکار باز می‌شوند</em></h2><p>لیست زنده از سرور دریافت می‌شود؛ سایت‌های ایرانی مستقیم و بقیه از تونل عبور می‌کنند.</p></div>
      <div class="san">
        <div class="card">
          <div class="card-h"><svg class="ic" style="color:var(--mg)"><use href="#i-route"/></svg><h3>دسته‌بندی‌ها</h3></div>
          <div class="packs" id="sanPacks"></div>
          <div class="note">این لیست هنگام اتصال به‌صورت خودکار در برنامه به‌روزرسانی می‌شود. می‌توانید دامنهٔ دلخواه هم داخل برنامه اضافه کنید.</div>
        </div>
        <div class="sanbox">
          <div class="sanbar"><input type="search" id="sanQ" placeholder="جستجوی دامنه… مثلاً openai" aria-label="جستجوی دامنه"><span class="cnt" id="sanCnt">0</span></div>
          <div class="sanlist" id="sanList"></div>
        </div>
      </div>
    </div>
  </section>

  <section id="faq" class="reveal">
    <div class="wrap">
      <div class="sh"><span class="kb">06 · FAQ</span><h2>پرسش‌های <em>پرتکرار</em></h2><p>اگر پاسخ‌تان اینجا نبود، پشتیبانی ۲۴ ساعته در دسترس است.</p></div>
      <div class="faq" id="faqList"></div>
    </div>
  </section>

  <section id="support" class="reveal">
    <div class="wrap">
      <div class="sh"><span class="kb">07 · SUPPORT</span><h2>پشتیبانی <em>فارسی</em></h2><p id="supSub">هر ساعت از شبانه‌روز، از طریق ربات بله پاسخ می‌دهیم.</p></div>
      <div class="sup" id="supGrid"></div>
      <div class="final">
        <h2 id="finTitle">همین حالا شروع کنید</h2>
        <p id="finSub">دانلود رایگان، بدون حساب، و اتصال با یک کلیک.</p>
        <div class="cta"><a class="btn p lg" href="#download"><svg class="ic"><use href="#i-down"/></svg> دانلود برنامه</a><a class="btn lg" id="finBot" href="#pricing"><svg class="ic"><use href="#i-send"/></svg> دریافت سریال رایگان</a></div>
      </div>
    </div>
  </section>
</main>

<footer>
  <div class="wrap">
    <div class="fgrid" id="fgrid">
      <div class="fabout">
        <a class="logo" href="#home"><span class="m">NG</span><span><b id="fBrand">NetGozar</b><span id="fTag">SECURE TUNNEL</span></span></a>
        <p id="fAbout">تحریم‌شکن هوشمند ویندوز با هستهٔ Xray؛ ساخته‌شده برای دسترسی آزاد، امن و پایدار به اینترنت.</p>
        <div class="fsocial" id="fSocial"></div>
        <div class="fbadges" id="fBadges"></div>
        <div class="flinks" id="fLinks">
          <a href="#download"><svg class="ic ic16"><use href="#i-down"/></svg> دانلود برنامه</a>
          <a href="/panel/"><svg class="ic ic16"><use href="#i-dash"/></svg> پنل کاربری</a>
          <a href="/legal.php"><svg class="ic ic16"><use href="#i-privacy"/></svg> حریم خصوصی</a>
          <a href="/legal.php#terms"><svg class="ic ic16"><use href="#i-terms"/></svg> شرایط استفاده</a>
          <a href="/legal.php#security"><svg class="ic ic16"><use href="#i-shield"/></svg> امنیت</a>
          <a href="#support"><svg class="ic ic16"><use href="#i-help"/></svg> پشتیبانی</a>
        </div>
      </div>
    </div>
    <div class="fbot">
      <span id="fCopy">© NetGozar — تمام حقوق محفوظ است.</span>
      <span class="tools">
        <button id="liteBtn" type="button"><svg class="ic ic16"><use href="#i-sparkle"/></svg> <span>کاهش جلوه‌ها</span></button>
        <a href="#home"><svg class="ic ic16"><use href="#i-up"/></svg> بازگشت به بالا</a>
      </span>
    </div>
  </div>
</footer>

<div class="dw" id="buy">
  <div class="sc" data-close="1"></div>
  <div class="pn">
    <div class="ph"><h3 id="buyTitle">خرید اشتراک</h3><button class="btn sm d" data-close="1" type="button" aria-label="بستن"><svg class="ic ic16"><use href="#i-x"/></svg></button></div>
    <div id="buyBody"></div>
  </div>
</div>

<div class="stickybuy" id="stickyBuy" hidden>
  <div class="sb-i"><b>خرید حجم</b><span id="sbPrice">از —</span></div>
  <a class="btn p" href="#pricing" data-sbgo="1">مشاهده پلن‌ها</a>
</div>

<div class="toasts" id="toasts"></div>

<script>
"use strict";
document.documentElement.classList.add("js");
var API_BASES=["api/routes/","netgozar-api/routes/","../netgozar-api/routes/","../routes/","routes/"];
var API="api/routes/app-config.php",APIROOT="api/routes/";
var ORDER=["home","app","download","features","how","pricing","sanction","faq","support"];
var DEFAULT={
 seo:{title:"NetGozar — تحریم‌شکن ویندوز و اندروید | دانلود رایگان",desc:"NetGozar تحریم‌شکن ویندوز و اندروید با هستهٔ Xray، DNS امن، مسیریابی هوشمند ایرانی و بهینه‌ساز بازی. دانلود رایگان + خرید اشتراک پرسرعت.",keywords:"تحریم شکن,دانلود vpn,xray,دی ان اس امن,تحریم شکن ویندوز,تحریم شکن اندروید,دانلود vpn اندروید,نت گذر",ogImage:"/assets/icon.png"},
 theme:{accent:"teal",radius:16,density:16,glow:26,fontScale:1},
 sections:{app:true,features:true,download:true,how:true,pricing:true,sanction:true,faq:true,support:true,legal:true,stats:true,strip:true},
 nav:[{label:"خانه",href:"#home"},{label:"اندروید",href:"#app"},{label:"دانلود",href:"#download"},{label:"قابلیت‌ها",href:"#features"},{label:"مراحل",href:"#how"},{label:"خرید",href:"#pricing"},{label:"مسیریابی",href:"#sanction"},{label:"پرسش‌ها",href:"#faq"},{label:"پشتیبانی",href:"#support"}],
 hero:{badge:"نسخهٔ جدید منتشر شد",title:"اینترنت آزاد،",accent:"بدون مرز",sub:"تحریم‌شکن هوشمند برای ویندوز و اندروید با هستهٔ Xray، DNS امن، مسیریابی هوشمند ایرانی و بهینه‌ساز بازی — فقط یک کلیک تا اتصال.",cta1:{label:"دانلود اندروید",href:"#app"},cta2:{label:"خرید اشتراک",href:"#pricing"},
  trust:["بدون لاگ ترافیک","پرداخت امن","پشتیبانی فارسی","به‌روزرسانی خودکار"],
  stats:[{v:"۱۲٬۴۰۰+",l:"نصب فعال"},{v:"۹۹٫۹٪",l:"آپتایم سرورها"},{v:"۴۸",l:"سرور در ۱۲ کشور"},{v:"۲۴/۷",l:"پشتیبانی"}]},
 strip:["VLESS · Reality","VMess · WS · gRPC","Trojan · TLS","Shadowsocks","حالت روت (TPROXY)","اتصال هوشمند","DNS over HTTPS","Kill Switch","Split Tunnel","Game Mode","شکستن TLS","Auto Core Update"],
 download:{title:"دانلود NetGozar برای ویندوز و اندروید",sub:"نسخهٔ ویندوز، پرتابل یا اپلیکیشن اندروید — نصب ساده و اتصال با یک ضربه.",
  windows:{label:"نسخهٔ نصبی",desc:"پیشنهاد ما برای بیشتر کاربران",version:"1.4.0",url:"",size:"۷۸ مگابایت",sha256:"",badge:"پیشنهادی"},
  portable:{label:"نسخهٔ پرتابل",desc:"بدون نصب، قابل اجرا از فلش",version:"1.4.0",url:"",size:"۸۲ مگابایت",sha256:""},
  android:{label:"NetGozar برای اندروید",desc:"تحریم‌شکن موبایل، رایگان و بدون حساب",version:"3.6.2",url:"https://github.com/hadinet1400/netgozar-android/releases/download/v3.6.2/NetGozar-3.6.2-arm64.apk",arm64:"https://github.com/hadinet1400/netgozar-android/releases/download/v3.6.2/NetGozar-3.6.2-arm64.apk",arm32:"https://github.com/hadinet1400/netgozar-android/releases/download/v3.6.2/NetGozar-3.6.2-arm32.apk",size:"۳۶ مگابایت",sha256:"",
    req:["اندروید ۷ به بالا (API 24)","حدود ۳۶ مگابایت فضای خالی","اجازهٔ ساخت VPN هنگام اولین اتصال","اجازهٔ اعلان برای نمایش وضعیت اتصال"]},
  req:["ویندوز ۱۰ یا ۱۱ (۶۴ بیتی)","۲ گیگابایت رم و ۳۰۰ مگابایت فضای خالی","اجرا با دسترسی Administrator برای تنظیم DNS","اتصال اینترنت برای دریافت هستهٔ Xray"],
  changelog:["افزودن بخش سایت‌های تحریمی با ورود TXT/JSON","بهینه‌سازی حالت بازی و پینگ زنده","دریافت خودکار هستهٔ Xray با تأیید SHA256","رفع مشکل اتصال در نسخهٔ پرتابل"]},
 features:[
  {icon:"bolt",accent:"cyan",title:"اتصال با یک کلیک",text:"حلقهٔ قدرت زنده، انتخاب سریع‌ترین سرور و اتصال خودکار هنگام اجرای برنامه."},
  {icon:"cpu",accent:"acid",title:"هستهٔ Xray همیشه به‌روز",text:"هسته به‌صورت خودکار از سرور دانلود و با SHA256 تأیید می‌شود؛ نیازی به دانلود دستی نیست."},
  {icon:"lock",accent:"violet",title:"DNS امن و ضدنشت",text:"DNS over HTTPS داخل تونل، جلوگیری از نشت DNS و امکان مسدودسازی QUIC."},
  {icon:"route",accent:"teal",title:"مسیریابی هوشمند ایران",text:"سایت‌های ایرانی مستقیم و سرویس‌های تحریمی از تونل؛ با پشتیبانی geosite و geoip."},
  {icon:"game",accent:"amber",title:"حالت بازی و پینگ زنده",text:"۹ بازی آماده، تست کیفیت ۵ نمونه‌ای، Lag Score و نمودار زندهٔ پینگ هر ۲ ثانیه."},
  {icon:"shield",accent:"magenta",title:"Kill Switch پیشرفته",text:"قطع فوری اینترنت هنگام افت تونل، حالت سخت‌گیر و لیست برنامه‌های مجاز."},
  {icon:"key",accent:"blue",title:"سرور و لینک اشتراک",text:"افزودن سرور با لینک VLESS/VMess/Trojan یا لینک اشتراک — بدون سریال و بدون ثبت‌نام."},
  {icon:"gauge",accent:"cyan",title:"سرعت‌سنج داخلی",text:"تست تأخیر، دانلود و آپلود برای یک سرور یا همهٔ سرورها به‌صورت موازی."},
  {icon:"tool",accent:"acid",title:"عیب‌یاب خودکار",text:"بررسی هسته، DNS، پورت‌ها و تونل با دکمهٔ رفع واقعی برای هر مشکل."},
  {icon:"eye",accent:"violet",title:"حریم خصوصی",text:"بدون ثبت ترافیک، تنظیمات رمزنگاری‌شده و جداسازی کامل فرایند رندر."},
  {icon:"cloud",accent:"teal",title:"به‌روزرسانی خودکار",text:"بررسی نسخهٔ جدید، دانلود در پس‌زمینه و نصب هنگام خروج از برنامه."},
  {icon:"server",accent:"amber",title:"مدیریت سرور حرفه‌ای",text:"افزودن گروهی لینک، ویرایش کامل فیلدها، علاقه‌مندی و مرتب‌سازی بر اساس پینگ."}],
 steps:[{title:"دانلود و نصب",text:"نسخهٔ نصبی یا پرتابل را بگیرید و اجرا کنید."},{title:"افزودن سرور",text:"لینک سرور یا لینک اشتراک خود را در تب «سرورها» اضافه کنید."},{title:"تست همه",text:"دکمهٔ «تست همه» پینگ واقعی همه را می‌گیرد و سریع‌ترین را نشان می‌دهد."},{title:"اتصال",text:"«اتصال هوشمند» را بزن یا روی حلقهٔ قدرت کلیک کن — تمام."}],
 pricing:{title:"خرید اشتراک تحریم‌شکن",sub:"پرداخت کارت‌به‌کارت، فعال‌سازی سریع، بدون تمدید خودکار.",note:"پس از پرداخت، رسید را در ربات بفرستید تا اشتراک فعال شود."},
 faq:[
  {q:"آیا استفاده از NetGozar رایگان است؟",a:"بله. برنامه کاملاً رایگان است، حساب و سریال ندارد و چیزی نمی‌فروشد. سرور یا لینک اشتراک خودتان را اضافه می‌کنید."},
  {q:"چرا هستهٔ Xray جداگانه دانلود می‌شود؟",a:"برای اینکه حجم برنامه کوچک بماند و هسته همیشه آخرین نسخه باشد. برنامه هنگام اولین اجرا هسته را از سرور رسمی می‌گیرد و صحت آن را با SHA256 بررسی می‌کند."},
  {q:"آیا ترافیک من ذخیره می‌شود؟",a:"خیر. هیچ محتوای ترافیکی ثبت نمی‌شود. فقط اطلاعات فنی دستگاه (نسخهٔ برنامه، سیستم‌عامل و مصرف حجم) برای مدیریت اشتراک نگه داشته می‌شود."},
  {q:"روی چند دستگاه می‌توانم استفاده کنم؟",a:"برنامه محدودیت دستگاه ندارد؛ روی هر دستگاهی می‌توانید لینک سرور یا لینک اشتراک خود را اضافه کنید."},
  {q:"پرداخت چگونه انجام می‌شود؟",a:"کارت‌به‌کارت. شمارهٔ کارت داخل برنامه و در همین صفحه هست؛ پس از واریز، عکس رسید را در ربات بفرستید تا اشتراک فعال شود."},
  {q:"اگر وصل نشد چه کنم؟",a:"از بخش «عیب‌یابی» داخل برنامه استفاده کنید؛ مشکلات هسته، DNS، پورت و تونل را خودکار شناسایی و رفع می‌کند. در غیر این صورت گزارش را برای پشتیبانی بفرستید."}],
 support:{sub:"هر ساعت از شبانه‌روز، از طریق ربات بله پاسخ می‌دهیم.",items:[
  {icon:"chat",accent:"cyan",label:"ربات بله",value:"@netgozar_bot",href:"https://ble.ir/netgozar_bot"},
  {icon:"mail",accent:"violet",label:"ایمیل",value:"support@netgozar.top",href:"mailto:support@netgozar.top"},
  {icon:"clock",accent:"acid",label:"ساعات پاسخ",value:"۹ صبح تا ۱۲ شب",href:""}]},
 final:{title:"همین حالا شروع کنید",sub:"دانلود رایگان، بدون حساب، و اتصال با یک کلیک."},
 footer:{about:"تحریم‌شکن هوشمند ویندوز با هستهٔ Xray؛ ساخته‌شده برای دسترسی آزاد، امن و پایدار به اینترنت.",
  columns:[{title:"محصول",links:[{label:"دانلود",href:"#download"},{label:"قابلیت‌ها",href:"#features"},{label:"تعرفه‌ها",href:"#pricing"},{label:"تغییرات نسخه",href:"#download"}]},
   {title:"راهنما",links:[{label:"شروع سریع",href:"#how"},{label:"پرسش‌های متداول",href:"#faq"},{label:"مسیریابی هوشمند",href:"#sanction"}]},
   {title:"ارتباط",links:[{label:"پشتیبانی",href:"#support"},{label:"ربات بله",href:"https://ble.ir/netgozar_bot"},{label:"پنل مدیریت",href:"/api/panel/index.html"}]}],
  social:[{icon:"chat",label:"بله",href:"https://ble.ir/netgozar_bot"},{icon:"mail",label:"ایمیل",href:"mailto:support@netgozar.top"},{icon:"globe",label:"وب‌سایت",href:"https://netgozar.top"}],
  badges:["بدون لاگ","پرداخت امن","ساخت ایران"],copy:"© NetGozar — تمام حقوق محفوظ است."}
};
var PACKS=[{id:"all",n:"همه",s:[]},{id:"ai",n:"هوش مصنوعی",s:["openai.com","chatgpt.com","anthropic.com","claude.ai","gemini.google.com","copilot.microsoft.com","perplexity.ai","huggingface.co","midjourney.com","deepseek.com","x.ai","mistral.ai"]},{id:"dev",n:"توسعه‌دهنده",s:["docker.io","docker.com","gcr.io","ghcr.io","npmjs.com","pypi.org","gitlab.com","bitbucket.org","jetbrains.com","azure.com","aws.amazon.com","tensorflow.org","pytorch.org","stackoverflow.com"]},{id:"media",n:"رسانه",s:["youtube.com","youtu.be","googlevideo.com","netflix.com","spotify.com","soundcloud.com","twitch.tv","vimeo.com","bbc.com","cnn.com","medium.com"]},{id:"social",n:"اجتماعی",s:["instagram.com","facebook.com","twitter.com","x.com","tiktok.com","linkedin.com","reddit.com","discord.com","telegram.org","whatsapp.com","pinterest.com"]},{id:"game",n:"بازی",s:["steampowered.com","steamcommunity.com","epicgames.com","riotgames.com","ea.com","ubisoft.com","battle.net","blizzard.com","activision.com","nvidia.com","xbox.com","playstation.com"]}];
var HUES={teal:["#2dd4bf","#22d3ee","#a879ff"],cyan:["#22d3ee","#4d8dff","#2dd4bf"],violet:["#a879ff","#ff4fa3","#4d8dff"],magenta:["#ff4fa3","#ffb020","#a879ff"],amber:["#ffb020","#ff4fa3","#a3e635"],acid:["#a3e635","#2dd4bf","#22d3ee"],blue:["#4d8dff","#a879ff","#22d3ee"],red:["#ff5470","#ffb020","#ff4fa3"]};
var ACC={cyan:"#22d3ee",teal:"#2dd4bf",violet:"#a879ff",magenta:"#ff4fa3",amber:"#ffb020",acid:"#a3e635",blue:"#4d8dff"};
var S={cfg:null,plans:[],pay:{},steps:[],san:[],brand:{},latest:{},core:null,sort:"default",pack:"all",sq:"",io:null,spy:null};

function $(i){return document.getElementById(i)}
function q(s,r){return (r||document).querySelector(s)}
function qa(s,r){return Array.prototype.slice.call((r||document).querySelectorAll(s))}
function E(s){return String(s==null?"":s).replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&#39;")}
function I(n,c){return '<svg class="ic'+(c?" "+c:"")+'"><use href="#i-'+(n||"bolt")+'"/></svg>'}
function num(n){return (Number(n)||0).toLocaleString("en-US")}
function deep(a,b){var o=Array.isArray(a)?a.slice():Object.assign({},a);if(!b||typeof b!=="object")return o;Object.keys(b).forEach(function(k){var v=b[k];if(v&&typeof v==="object"&&!Array.isArray(v)&&a&&a[k]&&typeof a[k]==="object"&&!Array.isArray(a[k]))o[k]=deep(a[k],v);else if(v!==undefined&&v!==null)o[k]=v});return o}
function rgb(h){h=String(h||"#22d3ee").replace("#","");if(h.length===3)h=h[0]+h[0]+h[1]+h[1]+h[2]+h[2];var n=parseInt(h,16);if(isNaN(n))n=0x22d3ee;return [(n>>16)&255,(n>>8)&255,n&255]}
function rgba(h,a){var c=rgb(h);return "rgba("+c[0]+","+c[1]+","+c[2]+","+a+")"}
function toast(m,t){var b=$("toasts"),e=document.createElement("div");e.className="toast "+(t||"in");e.innerHTML=I(t==="ok"?"check":"bolt","ic16")+'<span style="flex:1;min-width:0">'+E(m)+"</span>";b.appendChild(e);setTimeout(function(){e.classList.add("out");setTimeout(function(){e.remove()},280)},3400)}
function cp(t,m){if(navigator.clipboard&&navigator.clipboard.writeText)navigator.clipboard.writeText(String(t)).then(function(){toast(m||"کپی شد","ok")}).catch(function(){toast("کپی ناموفق","dg")});else toast("کپی پشتیبانی نمی‌شود","dg")}
function setTheme(t){
  t=t||{};var h=HUES[t.accent]||HUES.teal,a1=t.custom||h[0],a2=h[1],a3=h[2],r=document.documentElement.style;
  r.setProperty("--a1",a1);r.setProperty("--a2",a2);r.setProperty("--a3",a3);
  r.setProperty("--a1s",rgba(a1,.12));r.setProperty("--a1b",rgba(a1,.34));r.setProperty("--a1g",rgba(a1,.30));
  r.setProperty("--a2s",rgba(a2,.12));r.setProperty("--a2b",rgba(a2,.32));r.setProperty("--a2g",rgba(a2,.34));
  r.setProperty("--a3s",rgba(a3,.12));r.setProperty("--a3b",rgba(a3,.32));
  var rad=t.radius!=null?Number(t.radius):16;
  r.setProperty("--r",rad+"px");r.setProperty("--rl",(rad+10)+"px");r.setProperty("--rs",Math.max(6,rad-5)+"px");
  r.setProperty("--gap",(t.density!=null?t.density:16)+"px");
  r.setProperty("--glow",(t.glow!=null?t.glow:26)+"px");
  r.setProperty("--fs",t.fontScale||1);
  var g1=$("gs1"),g2=$("gs2"),g3=$("gs3");
  if(g1)g1.setAttribute("stop-color",a1);if(g2)g2.setAttribute("stop-color",a2);if(g3)g3.setAttribute("stop-color",a3);
}
function visibleSections(){var sec=S.cfg.sections||{};return ORDER.filter(function(id){return id==="home"||sec[id]!==false})}
function buildNav(){
  var vis=visibleSections(),map={};(S.cfg.nav||[]).forEach(function(n){var id=String(n.href||"").replace("#","");if(id)map[id]=n.label});
  var fallback={home:"خانه",app:"اندروید",download:"دانلود",features:"قابلیت‌ها",how:"مراحل",pricing:"خرید",sanction:"مسیریابی",faq:"پرسش‌ها",support:"پشتیبانی"};
  var items=vis.map(function(id){return {id:id,label:map[id]||fallback[id]||id}});
  $("nav").innerHTML=items.map(function(n){return '<a href="#'+n.id+'" data-nav="'+n.id+'">'+E(n.label)+"</a>"}).join("")+
    '<a class="navdl" href="#download" data-dlsys="android" title="دانلود اندروید"><svg class="ic ic16"><use href="#i-phone"/></svg> اندروید</a>'+
    '<a class="navdl dash" href="/panel/" title="پنل کاربری"><svg class="ic ic16"><use href="#i-dash"/></svg> پنل</a>';
  $("mnavLinks").innerHTML=items.map(function(n){return '<a class="mi" href="#'+n.id+'" data-nav="'+n.id+'" data-close="1">'+I("bolt","ic16")+E(n.label)+"</a>"}).join("");
}
function render(){
  var c=S.cfg,sec=c.sections||{};
  setTheme(c.theme);
  document.title=c.seo.title||document.title;
  $("mDesc").setAttribute("content",c.seo.desc||"");
  $("mKeys").setAttribute("content",c.seo.keywords||"");
  $("ogTitle").setAttribute("content",c.seo.title||"");
  $("ogDesc").setAttribute("content",c.seo.desc||"");
  $("ogImg").setAttribute("content",c.seo.ogImage||"/assets/icon.png");
  // اتصال بخش‌ها: پر کردن داده‌های ساختاریافته برای موتور جست‌وجو
  try{
    var ld={"@context":"https://schema.org","@type":"SoftwareApplication",
      "name":bn||"NetGozar","applicationCategory":"UtilitiesApplication","operatingSystem":"Windows, Android",
      "offers":{"@type":"Offer","price":"0","priceCurrency":"IRR"},
      "description":c.seo.desc||""};
    var el=$("ldjson");
    if(!el){el=document.createElement("script");el.type="application/ld+json";el.id="ldjson";document.head.appendChild(el)}
    el.textContent=JSON.stringify(ld);
  }catch(e){}
  var bn=(S.brand&&S.brand.name)||"NetGozar",tg=(S.brand&&S.brand.tagline)?String(S.brand.tagline).slice(0,26).toUpperCase():"SECURE TUNNEL";
  $("brandName").textContent=bn;$("fBrand").textContent=bn;$("brandTag").textContent=tg;$("fTag").textContent=tg;
  ORDER.forEach(function(id){if(id==="home")return;var e=$(id);if(e)e.hidden=sec[id]===false});
  var lgl=$("legal");if(lgl)lgl.hidden=sec.legal===false;
  $("strip").hidden=sec.strip===false;
  $("hstats").hidden=sec.stats===false;
  buildNav();
  $("heroBadge").innerHTML='<span class="dt"></span><span>'+E(c.hero.badge||"")+"</span>";
  $("heroTitle").innerHTML=E(c.hero.title||"")+"<em>"+E(c.hero.accent||"")+"</em>";
  $("heroSub").textContent=c.hero.sub||"";
  $("cta1").innerHTML=I("down")+E((c.hero.cta1||{}).label||"دانلود");$("cta1").setAttribute("href",(c.hero.cta1||{}).href||"#download");$("cta1").setAttribute("data-dlsys","android");
  $("cta2").innerHTML=I("cart")+E((c.hero.cta2||{}).label||"خرید");$("cta2").setAttribute("href",(c.hero.cta2||{}).href||"#pricing");
  $("hdrCta").innerHTML=I("down","ic16")+" "+E((c.hero.cta1||{}).label||"دانلود رایگان");
  $("hdrCta").setAttribute("href",(c.hero.cta1||{}).href||"#download");$("hdrCta").setAttribute("data-dlsys","android");
  $("trust").innerHTML=(c.hero.trust||[]).map(function(t){return "<span>"+I("check")+E(t)+"</span>"}).join("");
  $("hstats").innerHTML=(c.hero.stats||[]).map(function(s){return "<div><b>"+E(s.v)+"</b><span>"+E(s.l)+"</span></div>"}).join("");
  var mq=(c.strip||[]).map(function(t){return "<span>"+I("bolt")+E(t)+"</span>"}).join("");
  $("mq").innerHTML=mq+mq;
  $("dlTitle").innerHTML=E(c.download.title||"").replace("NetGozar","<em>NetGozar</em>");
  $("dlSub").textContent=c.download.sub||"";
  renderApp();
  renderDownload();
  $("featGrid").innerHTML=(c.features||[]).map(function(f){var col=ACC[f.accent]||"#22d3ee";return '<article class="card feat" style="--fc:'+col+";--fcs:"+rgba(col,.14)+";--fcb:"+rgba(col,.3)+'"><span class="fi">'+I(f.icon,"ic24")+"</span><h3>"+E(f.title)+"</h3><p>"+E(f.text)+"</p></article>"}).join("");
  $("stepGrid").innerHTML=(c.steps||[]).map(function(s,i){return '<div class="step" data-n="'+(i+1)+'"><span class="sn">'+(i+1)+"</span><h3>"+E(s.title)+"</h3><p>"+E(s.text)+"</p></div>"}).join("");
  $("prTitle").innerHTML=E(c.pricing.title||"").replace("اشتراک تحریم‌شکن","<em>اشتراک تحریم‌شکن</em>");
  $("prSub").textContent=c.pricing.sub||"";
  $("prNote").textContent=c.pricing.note||"";
  paintPlans();paintSan();
  $("faqList").innerHTML=(c.faq||[]).map(function(f){return "<details><summary>"+E(f.q)+'</summary><div class="a">'+E(f.a)+"</div></details>"}).join("");
  $("supSub").textContent=(c.support&&c.support.sub)||"";
  var supItems=((c.support&&c.support.items)||[]).slice();
  if(window.NG_SUPPORT_CHAT&&!supItems.some(function(x){return /چت مستقیم|آیدی بله/.test(x.label||"")})){
    if(window.NG_SUPPORT_CHAT_LINK)supItems.unshift({icon:"chat",accent:"cyan",label:"چت مستقیم با پشتیبانی",value:String(window.NG_SUPPORT_CHAT).replace(/^@/,""),href:window.NG_SUPPORT_CHAT_LINK});
    else supItems.unshift({icon:"chat",accent:"cyan",label:"آیدی بله پشتیبانی",value:String(window.NG_SUPPORT_CHAT),href:""});
  }
  $("supGrid").innerHTML=supItems.map(function(s){var col=ACC[s.accent]||"#22d3ee",st="--sc:"+col+";--scs:"+rgba(col,.14)+";--scb:"+rgba(col,.3);var inner='<span class="si">'+I(s.icon,"ic24")+"</span><b>"+E(s.label)+"</b><span>"+E(s.value||"—")+"</span>";return s.href?'<a href="'+E(s.href)+'" target="_blank" rel="noopener" style="'+st+'">'+inner+"</a>":'<div style="'+st+'">'+inner+"</div>"}).join("");
  $("finTitle").textContent=(c.final&&c.final.title)||"";
  $("finSub").textContent=(c.final&&c.final.sub)||"";
  var allSup=(c.support&&c.support.items)||[];
  var bot=allSup.filter(function(x){return x.href&&/ble\.ir/.test(x.href)&&/ربات/.test(x.label||"")})[0]||allSup.filter(function(x){return x.href&&/ble\.ir/.test(x.href)})[0];
  if(bot){$("finBot").setAttribute("href",bot.href);$("finBot").setAttribute("target","_blank");$("finBot").setAttribute("rel","noopener")}
  $("fAbout").textContent=(c.footer&&c.footer.about)||"";
  $("fSocial").innerHTML=((c.footer&&c.footer.social)||[]).filter(function(s){return s.href}).map(function(s){return '<a href="'+E(s.href)+'" target="_blank" rel="noopener" title="'+E(s.label)+'" aria-label="'+E(s.label)+'">'+I(s.icon)+"</a>"}).join("");
  $("fBadges").innerHTML=((c.footer&&c.footer.badges)||[]).map(function(b){return "<span>"+I("check","ic16")+E(b)+"</span>"}).join("");
  var fg=$("fgrid");qa(".fcol",fg).forEach(function(e){e.remove()});
  var cols=((c.footer&&c.footer.columns)||[]).slice(0,3);
  cols.forEach(function(col){
    var d=document.createElement("div");d.className="fcol";
    d.innerHTML="<h4>"+E(col.title)+"</h4><ul>"+(col.links||[]).map(function(l){var ext=/^https?:|^\//.test(l.href||"");return '<li><a href="'+E(l.href)+'"'+(ext?' target="_blank" rel="noopener"':"")+">"+E(l.label)+"</a></li>"}).join("")+"</ul>";
    fg.appendChild(d);
  });
  fg.style.gridTemplateColumns=cols.length?("1.7fr "+cols.map(function(){return "1fr"}).join(" ")):"1fr";
  $("fCopy").textContent=(c.footer&&c.footer.copy)||"";
  observe();spy();
}
function plansList(){
  var l=S.plans.slice(),per=function(p){return p.traffic_gb>0?p.price_toman/p.traffic_gb:1e12};
  if(S.sort==="cheap")l.sort(function(a,b){return a.price_toman-b.price_toman});
  else if(S.sort==="big")l.sort(function(a,b){return b.traffic_gb-a.traffic_gb});
  else if(S.sort==="per")l.sort(function(a,b){return per(a)-per(b)});
  else l.sort(function(a,b){return (a.sort_order||0)-(b.sort_order||0)});
  return l;
}
var DL_SYS="win";
function dlVer(){
  var c=S.cfg.download||{};
  return (S.latest&&S.latest.version)||(c.windows&&c.windows.version)||"1.4.0";
}
function dlCard(o,main,url,dc,extra){
  var col=main?getComputedStyle(document.documentElement).getPropertyValue("--a1").trim()||"#2dd4bf":getComputedStyle(document.documentElement).getPropertyValue("--a3").trim()||"#a879ff";
  if(dc)col=dc;
  var icon=o.icon||(main?"win":"box");
  return '<div class="dlc'+(main?" main":"")+(o.android?" android":"")+'" style="--dc:'+col+";--dcs:"+rgba(col,.3)+'">'+(o.badge?'<span class="badge">'+E(o.badge)+"</span>":"")+
  '<div class="top"><span class="di">'+I(icon,"ic24")+'</span><div><h3>'+E(o.label)+'</h3><div class="sub">'+E(o.desc||"")+"</div></div></div>"+
  '<div class="meta"><div><span>نسخه</span><b>'+E(o.version||"—")+'</b></div><div><span>حجم</span><b>'+E(o.size||"—")+'</b></div><div><span>سیستم</span><b>'+E(o.system||"Windows 10/11 · x64")+'</b></div>'+(o.sha256?'<div><span>SHA256</span><code>'+E(String(o.sha256).slice(0,32))+"…</code></div>":"")+"</div>"+
  '<div class="acts">'+(url?'<a class="btn '+(main?"p":"")+' full lg" href="'+E(url)+'" download rel="noopener">'+I("down")+" دانلود "+E(o.label)+"</a>":'<button class="btn '+(main?"p":"")+' full lg" type="button" data-soon="1">'+I("down")+" به‌زودی</button>")+
  (extra||"")+
  (o.sha256?'<button class="btn sm full" type="button" data-copy="'+E(o.sha256)+'">'+I("copy","ic16")+" کپی SHA256</button>":"")+"</div>"+
  (o.hint?'<div class="hintline">'+E(o.hint)+"</div>":"")+"</div>";
}
function renderApp(){
  var box=$("appBtns"),list=$("appList"),note=$("appNote");
  if(!box)return;
  var a=(S.cfg.download||{}).android||{};
  var ver=a.version||"3.6.2";
  // APK داخل مخزن نیست؛ در Releases منتشر می‌شود
  var gh="https://github.com/hadinet1400/netgozar-android/releases/download/v"+ver+"/NetGozar-"+ver;
  var arm64=a.arm64||(gh+"-arm64.apk");
  var arm32=a.arm32||(gh+"-arm32.apk");
  var main=a.url||arm64;
  box.innerHTML=
    '<a class="btn p lg" href="'+E(main)+'" download rel="noopener">'+I("down")+" دانلود اپ اندروید</a>"+
    '<a class="btn lg" href="'+E(arm32)+'" download rel="noopener">'+I("phone","ic16")+" arm32 (گوشی قدیمی)</a>"+
    '<a class="btn lg" href="#download" data-dlsys="android">'+I("help","ic16")+" همهٔ نسخه‌ها</a>";
  if(list){
    var items=a.features||[
      "اتصال با یک ضربه و انتخاب سریع‌ترین سرور",
      "ویجت صفحهٔ خانه و کاشی تنظیمات سریع",
      "حالت بدون سرور برای سایت‌های تحریمی",
      "قفل با اثر انگشت و گزارش عیب‌یابی"
    ];
    list.innerHTML=items.map(function(t){return "<li>"+I("check")+"<span>"+E(t)+"</span></li>"}).join("");
  }
  if(note)note.textContent="نسخهٔ "+ver+" · حدود "+(a.size||"۳۶ مگابایت")+" · نصب روی اندروید ۷ به بالا";
}
function renderDownload(){
  var c=S.cfg.download||{},ver=dlVer(),box=$("dlCards");
  if(!box)return;
  if(DL_SYS==="android"){
    var a=c.android||{};
    var aver=a.version||ver;
    var gh="https://github.com/hadinet1400/netgozar-android/releases/download/v"+aver+"/NetGozar-"+aver;
    var a64=a.arm64||(gh+"-arm64.apk"),a32=a.arm32||(gh+"-arm32.apk");
    var url=a.url||a64;
    var alt="";
    alt='<div class="alt"><a href="'+E(a64)+'" download rel="noopener">'+I("down","ic16")+" arm64 (بیشتر گوشی‌ها)</a>"+
        '<a href="'+E(a32)+'" download rel="noopener">'+I("down","ic16")+" arm32 (گوشی‌های قدیمی‌تر)</a></div>";
    box.innerHTML=dlCard({
      label:a.label||"NetGozar برای اندروید",desc:a.desc||"",version:a.version||ver,size:a.size||"۳۶ مگابایت",
      system:"Android 7+ · arm64 / arm32",sha256:a.sha256||"",icon:"phone",android:true,badge:"رایگان",
      hint:"فایل APK را نصب کن؛ در تب «سرورها» لینک سرورت را اضافه کن. برای اتصال، اجازهٔ VPN را تأیید کن (یا در تنظیمات «حالت روت» را روشن کن)."
    },true,url,"#a3e635",alt);
    $("dlReq").innerHTML=(a.req||[]).map(function(r){return "<li>"+I("check")+"<span>"+E(r)+"</span></li>"}).join("");
    var cl=[];
    if(a.notes)cl=[a.notes];
    $("clList").innerHTML=cl.length?cl.map(function(x){return "<li>"+E(x)+"</li>"}).join(""):"<li>—</li>";
    return;
  }
  box.innerHTML=dlCard(Object.assign({},c.windows,{version:(c.windows&&c.windows.version)||ver}),true,(c.windows&&c.windows.url)||(S.latest&&S.latest.url)||"")+
   dlCard(Object.assign({},c.portable,{version:(c.portable&&c.portable.version)||ver}),false,(c.portable&&c.portable.url)||"");
  $("dlReq").innerHTML=(c.req||[]).map(function(r){return "<li>"+I("check")+"<span>"+E(r)+"</span></li>"}).join("");
  var cl=(c.changelog&&c.changelog.length)?c.changelog:((S.latest&&S.latest.notes)?[S.latest.notes]:[]);
  $("clList").innerHTML=cl.length?cl.map(function(x){return "<li>"+E(x)+"</li>"}).join(""):"<li>—</li>";
  if(S.core&&S.core.sha256)$("coreNote").innerHTML="نسخهٔ فعال هسته: <code>"+E(S.core.version||"—")+"</code> · "+Math.round((S.core.size||0)/1048576)+"MB · تأیید خودکار SHA256 · <code>"+E(String(S.core.sha256).slice(0,20))+"…</code>";
}
function setDlSys(sys){
  DL_SYS=sys==="android"?"android":"win";
  var t=$("dlTabs");
  if(t)qa("[data-dl]",t).forEach(function(x){var on=x.getAttribute("data-dl")===DL_SYS;x.classList.toggle("on",on);x.setAttribute("aria-selected",on?"true":"false")});
  renderDownload();
}
function bindDlTabs(){
  var t=$("dlTabs");if(!t||t._b)return;t._b=1;
  // روی گوشی، تب اندروید پیش‌فرض باز می‌شود
  if(/Android|iPhone|iPad|Mobile/i.test(navigator.userAgent||"")){
    DL_SYS="android";
    qa("[data-dl]",t).forEach(function(x){var on=x.getAttribute("data-dl")==="android";x.classList.toggle("on",on);x.setAttribute("aria-selected",on?"true":"false")});
    renderDownload();
  }
  t.addEventListener("click",function(e){
    var b=e.target.closest("[data-dl]");if(!b)return;
    DL_SYS=b.getAttribute("data-dl");
    qa("[data-dl]",t).forEach(function(x){var on=x===b;x.classList.toggle("on",on);x.setAttribute("aria-selected",on?"true":"false")});
    renderDownload();
  });
}
function paintPlans(){
  var l=plansList();
  if(!l.length){
    $("planGrid").innerHTML='<div class="empty" style="grid-column:1/-1;text-align:center;padding:28px 18px;border:1px dashed var(--ln2);border-radius:18px">'+
      I("cart","ic32")+'<h3 style="font-size:15px;font-weight:900;margin:10px 0 6px">پلن‌ها در حال بارگذاری است</h3>'+
      '<p style="font-size:12.5px;color:var(--mu)">اگر نمایش داده نشد، از همین پایین حجم دلخواه بخر یا از ربات سفارش بده.</p></div>';
    return
  }
  $("planGrid").innerHTML=l.map(function(p,i){
    var per=p.traffic_gb>0?Math.round(p.price_toman/p.traffic_gb):0,hot=p.badge||i===1;
    return '<article class="plan'+(hot?" hot":"")+'">'+(p.badge?'<span class="pb">'+E(p.badge)+"</span>":"")+
    "<h3>"+E(p.name)+'</h3><div class="vol">'+E(p.traffic_gb)+"<small> GB</small></div>"+
    '<div class="days">'+I("clock","ic16")+" "+E(p.days||30)+" روز اعتبار</div>"+
    '<div class="price">'+num(p.price_toman)+" <small>تومان</small></div>"+
    (per?'<div class="per">'+num(per)+" تومان / گیگ</div>":"")+
    "<ul>"+((p.features&&p.features.length)?p.features:["اتصال نامحدود","سرورهای اختصاصی","پشتیبانی فارسی"]).map(function(f){return "<li>"+I("check")+"<span>"+E(f)+"</span></li>"}).join("")+"</ul>"+
    '<button class="btn '+(hot?"p":"")+' full" type="button" data-buy="'+E(p.id)+'">'+I("cart")+" خرید این پلن</button></article>";
  }).join("");
}
function sanBase(){
  var base=S.san.length?S.san:PACKS.reduce(function(a,p){return a.concat(p.s)},[]),seen={},out=[];
  base.forEach(function(d){var n=String(d).replace(/^domain:/,"").toLowerCase().trim();if(n&&!seen[n]){seen[n]=1;out.push(n)}});
  return out;
}
function sanList(){
  var out=sanBase();
  if(S.pack!=="all"){var p=PACKS.filter(function(x){return x.id===S.pack})[0];if(p)out=out.filter(function(d){return p.s.some(function(s){return d.indexOf(s)>=0||s.indexOf(d)>=0})})}
  if(S.sq)out=out.filter(function(d){return d.indexOf(S.sq)>=0});
  return out.sort();
}
function paintSan(){
  var total=sanBase().length;
  $("sanPacks").innerHTML=PACKS.map(function(p){var n=p.id==="all"?total:p.s.length;return '<button class="pack'+(S.pack===p.id?" on":"")+'" type="button" data-pack="'+p.id+'">'+E(p.n)+" <em>"+n+"</em></button>"}).join("");
  var l=sanList();
  $("sanCnt").textContent=num(l.length)+" دامنه";
  $("sanList").innerHTML=l.length?l.slice(0,220).map(function(d){return "<div>"+I("globe")+E(d)+"</div>"}).join("")+(l.length>220?'<div class="more">و '+num(l.length-220)+" دامنهٔ دیگر…</div>":""):'<div class="more">موردی یافت نشد</div>';
}
/* ---------- ابزار ارتباط با API سایت ---------- */
function apiRoot(){return APIROOT||"api/routes/"}
function apiCall(action,opt){
  opt=opt||{};
  var u=apiRoot()+"site.php?action="+encodeURIComponent(action)+"&_ts="+Date.now();
  var o={method:opt.body?"POST":"GET",headers:{"Accept":"application/json"},cache:"no-store",credentials:"same-origin"};
  if(opt.body){o.method="POST";o.headers["Content-Type"]="application/json";o.body=JSON.stringify(opt.body)}
  return fetch(u,o).then(function(r){return r.text().then(function(t){
    var d=null;try{d=JSON.parse(t)}catch(e){}
    if(!d){var e1=new Error("پاسخ سرور نامعتبر بود ("+r.status+")");e1.status=r.status;throw e1}
    if(!r.ok||d.error||d.ok===false){
      var err=new Error(d.error||("خطای "+r.status));
      err.status=r.status;
      // اطلاعات پاسخ (مثل سریال موجود یا کد خطا) را همراه خطا نگه دار
      err.payload=d;
      if(d.code)err.code=d.code;
      if(d.serial)err.serial=d.serial;
      throw err;
    }
    return d;
  })});
}

/* ---------- محاسبهٔ حجم دلخواه ---------- */
var CALC={gb:10,max:100,min:1,ppg:0};
function calcMax(){
  var m=0;
  if(S.plans.length){m=Math.max.apply(null,S.plans.map(function(p){return Number(p.traffic_gb)||0}))*2}
  if(CALC.ppg>0&&S.pay&&S.pay.minCustomGb)m=Math.max(m,200);
  return Math.max(20,Math.min(500,Math.round(m||100)));
}
function money(n){return (Number(n)||0).toLocaleString("fa-IR")}
function calcInit(){
  var ppg=Number((S.pay&&S.pay.pricePerGb)||0);
  CALC.ppg=ppg;
  CALC.max=calcMax();
  var minGb=Math.max(1,Math.round(Number((S.pay&&S.pay.minCustomGb)||1)));
  CALC.min=minGb;
  var r=$("calcGb");if(!r)return;
  r.min=minGb;r.max=CALC.max;
  if(CALC.gb<minGb)CALC.gb=minGb;
  if(CALC.gb>CALC.max)CALC.gb=CALC.max;
  r.value=CALC.gb;
  var chips=[1,5,10,20,50,100].filter(function(x){return x>=minGb&&x<=CALC.max});
  var box=$("calcChips");
  if(box)box.innerHTML=chips.map(function(x){return '<button type="button" data-gbset="'+x+'"'+(x===CALC.gb?' class="on"':'')+'>'+money(x)+' گیگ</button>'}).join("");
  calcPaint();
}
function calcPaint(){
  var r=$("calcGb");if(!r)return;
  var v=Number(r.value)||CALC.min;
  CALC.gb=v;
  var pct=(v-r.min)/Math.max(1,(r.max-r.min))*100;
  r.style.setProperty("--fill",pct.toFixed(1)+"%");
  $("calcValue").textContent=money(v);
  qa("#calcChips button").forEach(function(b){b.classList.toggle("on",Number(b.getAttribute("data-gbset"))===v)});
  var ppg=CALC.ppg;
  if(ppg>0){
    var total=v*ppg;
    $("calcPrice").textContent=money(total);
    $("calcPer").textContent=money(ppg)+" تومان به‌ازای هر گیگ";
    var btn=$("calcBuy");btn.disabled=false;btn.innerHTML='<svg class="ic"><use href="#i-cart"/></svg> خرید '+money(v)+' گیگ';
  }else{
    // اگر نرخ گیگ تنظیم نشده، نزدیک‌ترین پلن را پیشنهاد بده
    $("calcPrice").textContent="—";
    var best=null;
    S.plans.forEach(function(p){var d=Math.abs((Number(p.traffic_gb)||0)-v);if(!best||d<best.d)best={p:p,d:d}});
    $("calcPer").textContent=best?("نزدیک‌ترین پلن: "+best.p.name+" ("+money(best.p.traffic_gb)+" گیگ)"):"فروش حجم دلخواه فعلاً فعال نیست";
    var b2=$("calcBuy");b2.disabled=!best;b2.innerHTML='<svg class="ic"><use href="#i-cart"/></svg> '+(best?"خرید پلن نزدیک":"ناموجود");
  }
}

/* ---------- کشوی خرید ---------- */
var BUY={planId:0,gb:0,mode:"plan",busy:false,result:null};
function openBuy(id,gb){
  var p=null;
  if(id!==undefined&&id!==null&&String(id)!=="")p=S.plans.filter(function(x){return String(x.id)===String(id)})[0];
  if(!p&&id)toast("پلن یافت نشد","dg");
  BUY.planId=p?Number(p.id):0;
  BUY.gb=p?(Number(p.traffic_gb)||0):(Number(gb)||CALC.gb);
  BUY.mode=p?"plan":"custom";
  BUY.result=null;
  paintBuy();
  $("buy").classList.add("on");document.body.style.overflow="hidden";
}
/* ---------- کشوی خرید: سه مرحلهٔ کوتاه ---------- */
function buyStepHead(n,txt){
  return '<div class="bstp"><span class="bn">'+n+'</span><b>'+E(txt)+'</b></div>';
}

function paintBuy(){
  var p=S.plans.filter(function(x){return Number(x.id)===Number(BUY.planId)})[0];
  var gb=p?(Number(p.traffic_gb)||0):BUY.gb;
  var amount=p?Number(p.price_toman)||0:(CALC.ppg>0?Math.round(BUY.gb*CALC.ppg):0);
  var days=p?Number(p.days)||30:30;
  $("buyTitle").textContent=p?p.name:("حجم دلخواه");

  var serial="";
  try{serial=localStorage.getItem("ng_serial")||""}catch(e){}

  var sum='<div class="bsum">'+
    '<div><span>حجم</span><b>'+money(gb)+' گیگ</b></div>'+
    '<div><span>اعتبار</span><b>'+money(days)+' روز</b></div>'+
    '<div class="hi"><span>مبلغ</span><b>'+money(amount)+'</b><small>تومان</small></div>'+
  '</div>';

  var serialBox =
    buyStepHead(1,"سریال")+
    '<div class="srow">'+
      '<input id="buySerial" dir="ltr" placeholder="NG-XXXX-XXXX-XXXX" autocomplete="off" value="'+E(serial)+'">'+
      '<button class="btn sm" type="button" id="buyNewSerial">سریال ندارم</button>'+
    '</div>'+
    '<div class="hint" id="serialHint">اگر سریال نداری، شماره موبایل را بزن و «سریال ندارم» را انتخاب کن.</div>'+
    '<div class="srow" style="margin-top:8px">'+
      '<input id="buyPhone" type="tel" dir="ltr" inputmode="tel" placeholder="۰۹۱۲۳۴۵۶۷۸۹" autocomplete="tel" value="'+E(savedPhone())+'">'+
    '</div>';

  var payBox = buyStepHead(2,"پرداخت")+
    '<div class="cardrow"><span>شماره کارت</span><code id="buyCard">'+E(S.pay.card||"—")+'</code>'+
      (S.pay.card?'<button class="icbtn" type="button" data-copy="'+E(String(S.pay.card).replace(/\D/g,""))+'" aria-label="کپی">'+I("copy","ic16")+'</button>':'')+
    '</div>'+
    (S.pay.holder?'<div class="cardrow"><span>به نام</span><b>'+E(S.pay.holder)+'</b></div>':'');

  var receiptBox = buyStepHead(3,"رسید")+
    '<label class="drop" id="buyDrop"><input type="file" id="buyFile" accept="image/*" hidden>'+
      I("up","ic24")+'<span id="buyFileName">انتخاب عکس رسید</span></label>';

  // اگر کاربر سرویس فعال دارد، سفارش بعدی به حجم و زمان همان سرویس اضافه می‌شود
  var activeNote = '';
  try{
    var st=JSON.parse(localStorage.getItem("ng_active_plan")||"null");
    if(st&&st.serial===serial) activeNote='<div class="hint okhint" style="margin-top:8px">'+I("check","ic16")+' این سریال سرویس فعال دارد؛ حجم و زمان خرید جدید به همان سرویس اضافه می‌شود.</div>';
  }catch(e){}

  $("buyBody").innerHTML =
    sum + serialBox + activeNote + payBox + receiptBox +
    '<div class="brow"><button class="btn p full lg" type="button" id="buySubmit">پرداخت کردم، رسید را ثبت کن</button></div>'+
    '<div id="buyMsg" class="note" style="margin-top:10px;display:none"></div>'+
    '<div class="hint" style="text-align:center">با ثبت، کد پیگیری می‌گیری و سفارش برای بررسی می‌رود.</div>';

  var f=$("buyFile");
  if(f)f.addEventListener("change",function(){
    var n=$("buyFileName");
    if(n)n.textContent=(f.files&&f.files[0])?f.files[0].name:"انتخاب عکس رسید";
    var d=$("buyDrop");if(d)d.classList.toggle("has",!!(f.files&&f.files[0]));
    hideBuyMsg();
  });
}

function savedPhone(){try{return localStorage.getItem("ng_phone")||""}catch(e){return ""}}
function normPhone(v){
  var map={"۰":"0","۱":"1","۲":"2","۳":"3","۴":"4","۵":"5","۶":"6","۷":"7","۸":"8","۹":"9"};
  var p=String(v||"").replace(/[۰-۹]/g,function(d){return map[d]||""}).replace(/\D/g,"");
  if(p.length===10&&p.charAt(0)==="9")p="0"+p;
  if(p.length===12&&p.indexOf("989")===0)p="0"+p.slice(2);
  return /^09\d{9}$/.test(p)?p:"";
}
function hideBuyMsg(){var m=$("buyMsg");if(m){m.style.display="none";m.textContent=""}}
function buyMsg(m,cls){var e=$("buyMsg");if(!e)return;e.style.display="block";e.className="note "+cls;e.textContent=m}

/* ---------- سریال رایگان بدون ربات ---------- */
function requestSerial(){
  var b=$("buyNewSerial");if(b){b.disabled=true;b.textContent="در حال ساخت…"}
  apiCall("serial",{body:{}}).then(function(r){
    var s=$("buySerial");if(s)s.value=r.serial;
    try{localStorage.setItem("ng_serial",r.serial)}catch(e){}
    var h=$("serialHint");
    if(h)h.innerHTML='سریال شما ساخته شد و در کیف پول ذخیره شد.';
    toast("سریال ساخته شد","ok");
    if(b){b.disabled=false;b.textContent="سریال ندارم"}
  }).catch(function(e){
    buyMsg(e.message,"dg");
    if(b){b.disabled=false;b.textContent="سریال ندارم"}
  });
}

/* ---------- ثبت: سفارش + رسید ---------- */
function submitBuy(){
  if(BUY.busy)return;
  var el=$("buySerial");
  var serial=(el&&el.value||"").trim().toUpperCase();
  var fileEl=$("buyFile");
  var file=fileEl&&fileEl.files&&fileEl.files[0];

  if(!/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/.test(serial)){buyMsg("سریال را وارد کن یا «سریال ندارم» را بزن.","wn");return}
  if(!file){buyMsg("عکس رسید را انتخاب کن.","wn");return}
  if(file.size>8*1024*1024){buyMsg("حجم عکس بیش از ۸ مگابایت است.","wn");return}

  BUY.busy=true;BUY.pending=null;
  var btn=$("buySubmit");if(btn){btn.disabled=true;btn.textContent="در حال ثبت…"}
  hideBuyMsg();

  var pEl=$("buyPhone");
  var phone=normPhone(pEl&&pEl.value);
  if(!phone){buyMsg("شماره موبایل را درست وارد کنید (مثل ۰۹۱۲۳۴۵۶۷۸۹).","wn");return}
  try{localStorage.setItem("ng_phone",phone)}catch(e){}

  var body={serial:serial,phone:phone};
  if(BUY.mode==="plan")body.plan_id=BUY.planId;else body.gb=BUY.gb;

  apiCall("order",{body:body}).then(function(r){
    BUY.pending=r;
    try{if(r.has_plan)localStorage.setItem("ng_active_plan",JSON.stringify({serial:serial,at:Date.now()}));}catch(e){}
    try{localStorage.setItem("ng_serial",serial);localStorage.setItem("ng_last_order",String(r.order_id||""));localStorage.setItem("ng_last_code",String(r.code||""))}catch(e){}
    var rd=new FileReader();
    return new Promise(function(res){
      rd.onload=function(){res(rd.result)};
      rd.onerror=function(){res(null)};
      rd.readAsDataURL(file);
    }).then(function(dataUrl){
      if(!dataUrl)throw new Error("خواندن عکس ناموفق بود");
      return apiCall("receipt",{body:{code:r.code,order_id:r.order_id,serial:serial,phone:phone,data:dataUrl}}).then(function(){return r});
    });
  }).then(function(r){
    BUY.result=r;
    try{localStorage.setItem("ng_last_order",String(r.order_id||""));localStorage.setItem("ng_last_code",String(r.code||""))}catch(e){}
    paintBuyDone(r);
    toast("رسید ثبت شد","ok");
  }).catch(function(e){
    var msg=e.message||"ثبت ناموفق بود";
    if(BUY.pending){msg+=" — سفارش شما ساخته شد؛ کد پیگیری: "+BUY.pending.code+" (با همین کد یا سریالت دوباره رسید را بفرست)";}
    buyMsg(msg,"wn");
    toast("رسید ثبت نشد","wn");
  }).then(function(){
    BUY.busy=false;
    var b=$("buySubmit");if(b){b.disabled=false;b.textContent="پرداخت کردم، رسید را ثبت کن"}
  });
}

function paintBuyDone(r){
  var code=r.code||"";
  $("buyTitle").textContent="سفارش ثبت شد";
  $("buyBody").innerHTML=
    '<div class="okbox"><span class="okic">'+I("check","ic24")+'</span>'+
      '<div><b>رسید دریافت شد</b><span>پس از بررسی، حجم به سریال اضافه می‌شود.</span></div></div>'+
    '<div class="codebox">'+
      '<span>کد پیگیری</span>'+
      '<div class="coderow"><code id="doneCode">'+E(code)+'</code>'+
        '<button class="btn sm" type="button" data-copy="'+E(code)+'">'+I("copy","ic16")+' کپی</button></div>'+
    '</div>'+
    '<div class="kv" style="margin-top:10px">'+
      '<div><span>حجم</span><b>'+money(r.gb)+' گیگ</b></div>'+
      '<div><span>مبلغ</span><b>'+money(r.amount)+' تومان</b></div>'+
    '</div>'+
    '<div class="hint" style="text-align:center;margin-top:10px">این کد را نگه دار؛ با آن می‌توانی وضعیت را ببینی.</div>'+
    '<div class="brow">'+
      '<button class="btn sm" type="button" data-trackcode="'+E(code)+'">پیگیری</button>'+
      '<button class="btn sm" type="button" data-close="1">بستن</button>'+
    '</div>';
}

/* ---------- پیگیری سفارش ---------- */
function trackOrder(){
  var inp=$("trackInput"),out=$("trackOut");
  var raw=(inp&&inp.value||"").trim().replace(/^#/,"");
  if(!raw){toast("کد پیگیری یا شماره موبایل را وارد کن","wn");return}
  var code=raw.toUpperCase(), qs="";
  if(/^09\d{9}$/.test(raw.replace(/\D/g,""))) { qs="phone="+encodeURIComponent(raw.replace(/\D/g,"")); }
  else if(/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/i.test(code)) { qs="serial="+encodeURIComponent(code); }
  else if(/^[A-Z0-9]{6,16}$/.test(code)) { qs="code="+encodeURIComponent(code); }
  else { toast("کد پیگیری، شماره موبایل یا سریال را درست وارد کن","wn");return }
  if(qs.indexOf("code=")===0){
    try{var oid=localStorage.getItem("ng_last_order")||"";if(oid)qs+="&order_id="+encodeURIComponent(oid)}catch(e){}
  }
  out.innerHTML='<div class="note">در حال بررسی…</div>';
  fetch(apiRoot()+"site.php?action=order-status&"+qs+"&_ts="+Date.now(),{cache:"no-store"})
  .then(function(r){return r.json()}).then(function(d){
    if(!d||!d.ok||!d.order){out.innerHTML='<div class="note dg">'+(E((d&&d.error)||"سفارش پیدا نشد"))+'</div>';return}
    var o=d.order,cls=o.status==="approved"?"ok":(o.status==="pending"?"wn":"dg");
    out.innerHTML='<div class="note '+cls+'">'+
      '<div style="display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;margin-bottom:8px"><b>سفارش #'+money(o.id)+'</b><span>'+E(o.status_fa)+'</span></div>'+
      '<div style="font-size:12px;color:var(--mu)">حجم: '+money(o.gb)+' گیگ • مبلغ: '+money(o.amount)+' تومان</div>'+
      (o.code?'<div style="margin-top:8px;font-size:12px;color:var(--mu)">کد پیگیری: <code style="letter-spacing:1.5px">'+E(o.code)+'</code></div>':'')+
      (o.has_receipt?'<div style="margin-top:6px;font-size:12px;color:var(--ok)">📸 رسید شما ثبت شده است</div>':'<div style="margin-top:6px;font-size:12px;color:var(--mu)">📸 هنوز رسیدی برای این سفارش ثبت نشده</div>')+
      (o.note?'<div style="margin-top:6px;font-size:12px">یادداشت: '+E(o.note)+'</div>':'')+
      (o.status==="pending"?'<div class="brow" style="margin-top:10px"><button class="btn sm p" type="button" data-sendreceipt="'+E(o.code)+'">'+I("up","ic16")+' ارسال رسید برای این سفارش</button></div>':'')+
    '</div>';
  }).catch(function(e){out.innerHTML='<div class="note dg">'+E(e.message)+'</div>'});
}

/* ارسال رسید برای سفارشی که از قبل ساخته شده (کد گم شده یا آپلود ناموفق) */
function openReceiptFor(code){
  if(!code)return;
  $("buyTitle").textContent="ارسال رسید";
  $("buyBody").innerHTML=
    '<div class="codebox"><span>کد پیگیری</span><div class="coderow"><code>'+E(code)+'</code></div></div>'+
    '<div class="bstp" style="margin-top:14px"><span class="bn">۱</span><b>شماره موبایل</b></div>'+
    '<div class="srow"><input id="rcPhone" type="tel" dir="ltr" inputmode="tel" placeholder="۰۹۱۲۳۴۵۶۷۸۹" value="'+E(savedPhone())+'"></div>'+
    '<div class="bstp"><span class="bn">۲</span><b>رسید</b></div>'+
    '<label class="drop" id="rcDrop"><input type="file" id="rcFile2" accept="image/*" hidden>'+I("up","ic24")+'<span id="rcName">انتخاب عکس رسید</span></label>'+
    '<div class="brow"><button class="btn p full lg" type="button" id="rcSend">ثبت رسید</button></div>'+
    '<div id="rcMsg" class="note" style="margin-top:10px;display:none"></div>';
  $("buy").classList.add("on");document.body.style.overflow="hidden";
  var f=$("rcFile2");
  if(f)f.addEventListener("change",function(){
    var n=$("rcName");if(n)n.textContent=(f.files&&f.files[0])?f.files[0].name:"انتخاب عکس رسید";
    var d=$("rcDrop");if(d)d.classList.toggle("has",!!(f.files&&f.files[0]));
  });
  var dr=$("rcDrop");
  if(dr)dr.addEventListener("click",function(){if(f)f.click()});
  var btn=$("rcSend");
  if(btn)btn.addEventListener("click",function(){
    var file=f&&f.files&&f.files[0];
    var m=$("rcMsg");
    function err(t){if(m){m.style.display="block";m.className="note dg";m.textContent=t}toast(t,"dg")}
    if(!file){err("عکس رسید را انتخاب کن.");return}
    if(file.size>8*1024*1024){err("حجم عکس بیش از ۸ مگابایت است.");return}
    var ph=normPhone($("rcPhone")&&$("rcPhone").value);
    btn.disabled=true;btn.textContent="در حال ارسال…";
    var rd=new FileReader();
    rd.onload=function(){
      apiCall("receipt",{body:{code:code,phone:ph,data:rd.result}}).then(function(){
        if(m){m.style.display="block";m.className="note ok";m.textContent="رسید ثبت شد. پس از بررسی، حجم اضافه می‌شود."}
        toast("رسید ثبت شد","ok");
      }).catch(function(e){err(e.message)}).then(function(){btn.disabled=false;btn.textContent="ثبت رسید"});
    };
    rd.onerror=function(){err("خواندن عکس ناموفق بود");btn.disabled=false;btn.textContent="ثبت رسید"};
    rd.readAsDataURL(file);
  });
}

function closeAll(){qa(".dw.on,.mnav.on").forEach(function(e){e.classList.remove("on")});document.body.style.overflow="";$("burger").setAttribute("aria-expanded","false")}
function observe(){
  var els=qa(".reveal");
  if(!("IntersectionObserver" in window)){els.forEach(function(e){e.classList.add("in")});return}
  if(S.io)S.io.disconnect();
  S.io=new IntersectionObserver(function(en){en.forEach(function(x){if(x.isIntersecting){x.target.classList.add("in");S.io.unobserve(x.target)}})},{threshold:.06,rootMargin:"0px 0px -40px 0px"});
  els.forEach(function(e){if(!e.classList.contains("in"))S.io.observe(e)});
}
function spy(){
  if(!("IntersectionObserver" in window))return;
  if(S.spy)S.spy.disconnect();
  S.spy=new IntersectionObserver(function(en){
    en.forEach(function(x){
      if(!x.isIntersecting)return;
      var id=x.target.id;
      qa("[data-nav]").forEach(function(a){a.classList.toggle("on",a.getAttribute("data-nav")===id)});
    });
  },{rootMargin:"-45% 0px -50% 0px"});
  visibleSections().forEach(function(i){var e=$(i);if(e)S.spy.observe(e)});
}
function apply(cfg,extra){
  if(extra&&(extra.supportChat||extra.supportChatLink)){window.NG_SUPPORT_CHAT_LINK=extra.supportChatLink||"";window.NG_SUPPORT_CHAT=extra.supportChat||""}
  S.cfg=deep(DEFAULT,cfg||{});
  // داده‌های قدیمی «تلگرام» بدون لینک را به بله تبدیل می‌کند تا سایت و ربات یکسان باشند
  (function(){
    var bale="https://ble.ir/"+(String((extra&&extra.brand&&extra.brand.bot)||"netgozar_bot").replace(/^@/,""));
    var fix=function(it){if(!it||it.label!=="تلگرام")return it;it.label="بله";if(!it.href)it.href=bale;return it};
    if(S.cfg.support&&S.cfg.support.items)S.cfg.support.items=S.cfg.support.items.map(fix);
    if(S.cfg.footer&&S.cfg.footer.social)S.cfg.footer.social=S.cfg.footer.social.map(function(x){if(x&&x.label==="تلگرام"&&!x.href){x.label="بله";x.href=bale}return x});
    if(S.cfg.support&&/تلگرام/.test(String(S.cfg.support.sub||"")))S.cfg.support.sub=String(S.cfg.support.sub).replace(/\s*یا تلگرام/,"").replace(/تلگرام یا\s*/,"");
  })();
  if(extra){
    if(extra.plans&&extra.plans.length)S.plans=extra.plans.map(function(p){return{id:p.id,name:p.name,traffic_gb:Number(p.traffic_gb)||0,price_toman:Number(p.price_toman)||0,days:Number(p.days)||30,badge:p.badge||"",features:p.features||[],sort_order:Number(p.sort_order)||0}});
    if(extra.payment)S.pay=extra.payment;
    if(extra.buySteps&&extra.buySteps.length)S.steps=extra.buySteps;
    if(extra.sanctionSites&&extra.sanctionSites.length)S.san=extra.sanctionSites;
    if(extra.brand)S.brand=extra.brand;
    if(extra.latest)S.latest=extra.latest;
    if(extra.core)S.core=extra.core;
  }
  render();
}
function seedPlans(){
  // هیچ قیمت ساختگی نمایش داده نمی‌شود؛ تا وقتی پلن واقعی از سرور نیاید، فهرست خالی می‌ماند
  S.plans=[];
}
document.addEventListener("click",function(e){
  var t=e.target;
  function up(a){var n=t,g=0;while(n&&n!==document&&g++<30){if(n.nodeType===1&&n.hasAttribute&&n.hasAttribute(a))return n;n=n.parentNode}return null}
  var cl=up("data-close");if(cl){closeAll();return}
  var bu=up("data-buy");if(bu){e.preventDefault();openBuy(bu.getAttribute("data-buy"));return}
  var sb=up("data-sbgo");
  if(sb){e.preventDefault();var pr=$("pricing");
    if(pr){var hd=parseInt(getComputedStyle(document.documentElement).getPropertyValue("--hd"),10)||70;
      window.scrollTo({top:Math.max(0,pr.getBoundingClientRect().top+window.pageYOffset-hd-14),behavior:"smooth"})}
    return}
  var gs=up("data-gbset");if(gs){e.preventDefault();var gv=Number(gs.getAttribute("data-gbset"));var rg=$("calcGb");if(rg){rg.value=gv}calcPaint();return}
  var co=up("data-copy");if(co){e.preventDefault();cp(co.getAttribute("data-copy"),"کپی شد");return}
  var so=up("data-soon");if(so){e.preventDefault();toast("لینک دانلود به‌زودی فعال می‌شود","in");return}
  var pk=up("data-pack");if(pk){e.preventDefault();S.pack=pk.getAttribute("data-pack");paintSan();return}
  var sr=up("data-s");if(sr){e.preventDefault();S.sort=sr.getAttribute("data-s");qa("#prSort button").forEach(function(b){b.classList.toggle("on",b===sr)});paintPlans();return}
  var a=t.closest?t.closest("a[href^='#']"):null;
  if(a){var id=a.getAttribute("href").slice(1),el=id&&$(id);
    if(el){e.preventDefault();closeAll();
      var hd=parseInt(getComputedStyle(document.documentElement).getPropertyValue("--hd"),10)||70;
      var y=el.getBoundingClientRect().top+window.pageYOffset-hd-14;
      window.scrollTo({top:Math.max(0,y),behavior:"smooth"});
      try{history.replaceState(null,"","#"+id)}catch(x){}
    }}
});
$("burger").addEventListener("click",function(){var on=$("mnav").classList.toggle("on");document.body.style.overflow=on?"hidden":"";this.setAttribute("aria-expanded",on?"true":"false")});
$("sanQ").addEventListener("input",function(){S.sq=this.value.trim().toLowerCase();paintSan()});
(function(){
  var rg=$("calcGb");
  if(rg)rg.addEventListener("input",calcPaint);
  qa("[data-gb]").forEach(function(b){b.addEventListener("click",function(){
    var d=Number(b.getAttribute("data-gb"))||0,r=$("calcGb");
    if(!r)return;
    var v=Math.max(Number(r.min)||1,Math.min(Number(r.max)||100,(Number(r.value)||CALC.gb)+d));
    r.value=v;calcPaint();
  })});
  var cb=$("calcBuy");
  if(cb)cb.addEventListener("click",function(){
    var ppg=CALC.ppg;
    if(ppg>0){openBuy(null,CALC.gb);return}
    var v=CALC.gb,best=null;
    S.plans.forEach(function(p){var d=Math.abs((Number(p.traffic_gb)||0)-v);if(!best||d<best.d)best={p:p,d:d}});
    if(best)openBuy(best.p.id);else toast("فروش حجم دلخواه فعلاً فعال نیست","wn");
  });
  var tb=$("trackBtn");
  if(tb)tb.addEventListener("click",trackOrder);
  var ti=$("trackInput");
  if(ti)ti.addEventListener("keydown",function(e){if(e.key==="Enter"){e.preventDefault();trackOrder()}});
  document.addEventListener("click",function(e){
    var t=e.target;
    if(t&&t.id==="buySubmit"){e.preventDefault();submitBuy();return}
    if(t&&t.id==="buyNewSerial"){e.preventDefault();requestSerial();return}
    var sr2=t&&t.closest?t.closest("[data-sendreceipt]"):null;
    if(sr2){e.preventDefault();openReceiptFor(sr2.getAttribute("data-sendreceipt"));return}
    var bs=t&&t.closest?t.closest("[data-buyserial]"):null;
    if(bs){e.preventDefault();var sr=bs.getAttribute("data-buyserial");
      try{localStorage.setItem("ng_serial",sr)}catch(x){}
      openBuy(null,CALC.gb||10);
      var si=$("buySerial");if(si)si.value=sr;return}
    var tc=t&&t.closest?t.closest("[data-trackcode]"):null;
    if(tc){e.preventDefault();var c=tc.getAttribute("data-trackcode");closeAll();
      var ti=$("trackInput");if(ti)ti.value=c;
      var pr=$("pricing");if(pr){var hd=parseInt(getComputedStyle(document.documentElement).getPropertyValue("--hd"),10)||70;
        window.scrollTo({top:Math.max(0,pr.getBoundingClientRect().top+window.pageYOffset-hd-14),behavior:"smooth"})}
      setTimeout(trackOrder,420);return}
  });
  var drop=$("buyDrop");
  if(drop)drop.addEventListener("click",function(){var f=$("buyFile");if(f)f.click()});
  var ti0=$("trackInput");
  if(ti0&&!ti0.value){try{var lc=localStorage.getItem("ng_last_code");if(lc)ti0.value=lc}catch(e){}}
  var gs=$("gsBtn");
  if(gs)gs.addEventListener("click",function(){
    var ph=normPhone($("gsPhone")&&$("gsPhone").value);
    if(!ph){toast("شماره موبایل را درست وارد کنید","wn");var gi=$("gsPhone");if(gi)gi.focus();return}
    gs.disabled=true;var old=gs.textContent;gs.textContent="در حال ساخت…";
    apiCall("serial",{body:{phone:ph}}).then(function(r){
      var out=$("gsOut");
      if(out){
        out.hidden=false;
        out.innerHTML='<code>'+E(r.serial)+'</code>'+
          '<button class="btn sm p" type="button" data-copy="'+E(r.serial)+'">'+I("copy","ic16")+' کپی</button>'+
          '<button class="btn sm" type="button" data-buyserial="'+E(r.serial)+'">'+I("cart","ic16")+' خرید حجم</button>';
      }
      try{localStorage.setItem("ng_serial",r.serial)}catch(e){}
      toast("سریال ساخته شد","ok");
    }).catch(function(e){
      var m=e.message||"ساخت سریال ناموفق بود";
      var out=$("gsOut");
      if(out){
        out.hidden=false;
        out.innerHTML='<div style="flex:1;font-size:12px;color:var(--wn)">'+E(m)+'</div>'+
          (e.serial?'<button class="btn sm" type="button" data-buyserial="'+E(e.serial)+'">'+I("cart","ic16")+' خرید حجم</button>':'');
      }
      if(e.serial){try{localStorage.setItem("ng_serial",e.serial)}catch(x){}}
      toast(m,"wn");
    }).then(function(){gs.disabled=false;gs.textContent=old});
  });
})();
$("liteBtn").addEventListener("click",function(){
  var on=document.body.classList.toggle("lite");
  try{localStorage.setItem("ng_site_lite",on?"1":"0")}catch(e){}
  this.querySelector("span").textContent=on?"جلوه‌های کامل":"کاهش جلوه‌ها";
  if(on)qa(".reveal").forEach(function(e){e.classList.add("in")});
  toast(on?"جلوه‌ها کاهش یافت":"جلوه‌های کامل فعال شد","in");
});
document.addEventListener("keydown",function(e){if(e.key==="Escape")closeAll()});
document.addEventListener("visibilitychange",function(){document.body.classList.toggle("paused",document.hidden)});
document.addEventListener("click",function(e){
  var a=e.target.closest&&e.target.closest("[data-dlsys]");
  if(a){setDlSys(a.getAttribute("data-dlsys"));}
});
var ticking=false;
window.addEventListener("scroll",function(){
  if(ticking)return;ticking=true;
  requestAnimationFrame(function(){
    var h=document.documentElement.scrollHeight-window.innerHeight;
    $("prog").style.width=(h>0?Math.min(100,window.pageYOffset/h*100):0)+"%";
    $("hdr").classList.toggle("stuck",window.pageYOffset>12);
    updateSticky();
    ticking=false;
  });
},{passive:true});
window.addEventListener("resize",function(){if(window.innerWidth>1080)closeAll();S.heroH=0});
(function(){
  var on=false,ms=0,t=null;
  $("orbBtn").addEventListener("click",function(){
    on=!on;$("orb").classList.toggle("on",on);
    $("orbState").textContent=on?"متصل":"آماده";
    if(t){clearInterval(t);t=null}
    if(on){ms=32;$("orbMs").textContent=ms+" ms";t=setInterval(function(){ms=Math.max(18,Math.min(90,ms+Math.round((Math.random()-.5)*12)));$("orbMs").textContent=ms+" ms"},1400);toast("نمایش اتصال — نسخهٔ دمو","ok")}
    else $("orbMs").textContent="— ms";
  });
})();
window.addEventListener("message",function(e){
  if(e.origin!==location.origin)return;
  var d=e.data;if(!d||d.ng!=="preview")return;
  apply(d.landing,d.extra||null);
});
/* ---------- یافتن مسیر واقعی API ---------- */
/* ---------- نوار خرید چسبان (موبایل) ---------- */
function updateSticky(){
  var el=$("stickyBuy");if(!el)return;
  if(window.innerWidth>720){el.hidden=true;el.classList.remove("show");return}
  var y=window.pageYOffset;
  // محاسبهٔ سبک: ارتفاع هیرو یک بار کش می‌شود، نه در هر اسکرول
  var heroH=S.heroH||(S.heroH=(($("home")&&$("home").offsetHeight)||600));
  var pastHero=y>heroH*0.85;
  var pr=$("pricing");
  var atPricing=pr?Math.abs(pr.getBoundingClientRect().top)<window.innerHeight*0.75:false;
  var show=pastHero&&!atPricing;
  el.hidden=!show;
  if(show)requestAnimationFrame(function(){el.classList.add("show")});
  else el.classList.remove("show");
  if(!S.sbSet){
    var bp=$("sbPrice");
    if(bp){
      var l=S.plans.slice().sort(function(a,b){return (Number(a.price_toman)||0)-(Number(b.price_toman)||0)});
      if(l.length)bp.textContent="از "+money(l[0].price_toman)+" تومان";
      else if(CALC.ppg>0)bp.textContent="هر گیگ "+money(CALC.ppg)+" تومان";
      else bp.textContent="حجم دلخواه";
      S.sbSet=true;
    }
  }
}

/* مسیرها را هم‌زمان امتحان می‌کنیم تا اولین پاسخ سالم زودتر برسد */
function probeApi(){
  var cached=null;
  try{cached=localStorage.getItem("ng_api_root")}catch(e){}
  var list=API_BASES.slice();
  if(cached&&list.indexOf(cached)>0){list=list.filter(function(b){return b!==cached});list.unshift(cached)}
  var ctrl=window.AbortController?new AbortController():null;
  var tries=list.map(function(base){
    return fetch(base+"site.php?action=catalog&_ts="+Date.now(),{cache:"no-store",headers:{"Accept":"application/json"},signal:ctrl?ctrl.signal:undefined})
      .then(function(r){return r.text().then(function(t){var d=null;try{d=JSON.parse(t)}catch(e){}
        if(!d||!d.ok)throw new Error("bad");return {base:base,cat:d}})})
      .catch(function(){return Promise.reject(new Error("bad"))});
  });
  return Promise.any?Promise.any(tries).then(function(hit){
    APIROOT=hit.base;API=hit.base+"app-config.php";
    try{localStorage.setItem("ng_api_root",hit.base)}catch(e){}
    if(ctrl)ctrl.abort();
    return hit;
  }).catch(function(){return null}):Promise.all(tries.map(function(p){return p.catch(function(){return null})})).then(function(arr){
    var hit=arr.filter(function(x){return x})[0]||null;
    if(hit){APIROOT=hit.base;API=hit.base+"app-config.php";try{localStorage.setItem("ng_api_root",hit.base)}catch(e){}}
    return hit;
  });
}
function applyCatalog(cat){
  if(!cat||!cat.plans)return;
  S.plans=(cat.plans||[]).map(function(p){return{id:p.id,name:p.name,traffic_gb:Number(p.traffic_gb)||0,price_toman:Number(p.price_toman)||0,days:Number(p.days)||30,badge:p.badge||"",features:p.features||[],sort_order:Number(p.sort_order)||0}});
  if(cat.payment)S.pay={card:cat.payment.card,holder:cat.payment.holder,pricePerGb:cat.payment.price_per_gb,minCustomGb:cat.payment.min_custom_gb,note:cat.payment.note};
  if(cat.app&&cat.app.url)S.latest={version:cat.app.version,url:cat.app.url,sha256:cat.app.sha256,notes:cat.app.notes};
  if(cat.stats){
    var st=(S.cfg&&S.cfg.hero&&S.cfg.hero.stats)||[];
    if(cat.stats.servers>0&&st.length>=3){
      st=st.slice();st[2]={v:money(cat.stats.servers),l:"سرور فعال"};S.cfg.hero.stats=st;
    }
  }
  render();
  calcInit();
  updateSticky();
}
(function boot(){
  (function(){
    var v=null;try{v=localStorage.getItem("ng_site_lite")}catch(e){}
    var lite;
    if(v!=null)lite=v==="1";
    else{try{
      var cn=navigator.connection||{};
      lite=(navigator.deviceMemory&&navigator.deviceMemory<=4)||
           (navigator.hardwareConcurrency&&navigator.hardwareConcurrency<=4)||
           cn.saveData===true||/2g|slow-2g/i.test(cn.effectiveType||"")||
           window.innerWidth<720||
           window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    }catch(e){lite=false}}
    if(lite){document.body.classList.add("lite");var lb=$("liteBtn");if(lb&&lb.querySelector("span"))lb.querySelector("span").textContent="جلوه‌های کامل"}
  })();
  bindDlTabs();
  seedPlans();
  apply(null,null);
  calcInit();
  probeApi().then(function(hit){
    if(!hit||!hit.cat)return;
    applyCatalog(hit.cat);   // پلن‌ها و نرخ‌ها همان لحظه نمایش داده می‌شوند
    var conf=function(){fetch(API+"?_ts="+Date.now(),{cache:"no-store"}).then(function(r){return r.json()}).then(function(d){apply(d.landing,d)}).catch(function(){})};
    if(window.requestIdleCallback)requestIdleCallback(conf,{timeout:2500});else setTimeout(conf,600);
  }).catch(function(){});
})();
</script>
</body>
</html>