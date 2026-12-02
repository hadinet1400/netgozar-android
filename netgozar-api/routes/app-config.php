<?php
error_reporting(E_ALL);
ini_set('display_errors','0');
ob_start();
register_shutdown_function(function(){
    $e=error_get_last();
    if($e&&in_array($e['type'],array(E_ERROR,E_PARSE,E_CORE_ERROR,E_COMPILE_ERROR),true)){
        while(ob_get_level()>0)ob_end_clean();
        if(!headers_sent()){http_response_code(500);header('Content-Type: application/json; charset=utf-8');header('Access-Control-Allow-Origin: *');}
        echo json_encode(array('error'=>'FATAL: '.$e['message']),JSON_UNESCAPED_UNICODE);
    }
});
try{ if(is_file(__DIR__.'/../config.php')) require_once __DIR__.'/../config.php'; }catch(Throwable $e){}
if(!defined('NG_BUILD')) define('NG_BUILD','2026-11-29-botsync');

function acDb():PDO{
    static $db=null; if($db!==null)return $db;
    if(function_exists('getDb')){ try{ $db=getDb(); $db->setAttribute(PDO::ATTR_ERRMODE,PDO::ERRMODE_EXCEPTION); $db->setAttribute(PDO::ATTR_DEFAULT_FETCH_MODE,PDO::FETCH_ASSOC); $db->query('SELECT 1')->fetch(); return $db; }catch(Throwable $e){ $db=null; } }
    $f=__DIR__.'/../cache/db.json';
    if(!is_file($f)) throw new RuntimeException('DB unavailable');
    $c=json_decode((string)file_get_contents($f),true);
    $db=new PDO('mysql:host='.$c['host'].';dbname='.$c['name'].';charset=utf8mb4',$c['user'],$c['pass'],array(PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION,PDO::ATTR_DEFAULT_FETCH_MODE=>PDO::FETCH_ASSOC));
    return $db;
}
function acQ($s,$p=array()){ $x=acDb()->prepare($s); $x->execute($p); return $x; }
function acAll():array{ static $c=null; if($c!==null)return $c; try{ $c=acDb()->query('SELECT key_name,value FROM ng_settings')->fetchAll(PDO::FETCH_KEY_PAIR); if(!is_array($c))$c=array(); }catch(Throwable $e){ $c=array(); } return $c; }
function acGet($k,$d=''){ $a=acAll(); return array_key_exists($k,$a)&&$a[$k]!==null?(string)$a[$k]:$d; }
function acJson($k,$d){ $r=acGet($k,''); if($r==='')return $d; $j=json_decode($r,true); return is_array($j)?$j:$d; }
function acBody():array{ static $b=null; if($b!==null)return $b; $r=file_get_contents('php://input'); $j=($r!==''&&$r!==false)?json_decode($r,true):null; $b=is_array($j)?$j:(is_array($_POST)?$_POST:array()); return $b; }
function acHead(){ if(headers_sent())return; header('Content-Type: application/json; charset=utf-8'); header('Access-Control-Allow-Origin: *'); header('Access-Control-Allow-Headers: Content-Type, Authorization, X-NG-Token'); header('Access-Control-Allow-Methods: GET, POST, OPTIONS'); header('X-Content-Type-Options: nosniff'); }
function acOut($d,$code=200,$ttl=0){
    while(ob_get_level()>0)ob_end_clean(); acHead();
    if($ttl>0){ $j=json_encode($d,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES); $et='"a'.md5($j).'"';
        header('Cache-Control: public, max-age='.$ttl.', stale-while-revalidate=120'); header('ETag: '.$et);
        if(isset($_SERVER['HTTP_IF_NONE_MATCH'])&&trim($_SERVER['HTTP_IF_NONE_MATCH'])===$et){http_response_code(304);exit;}
        http_response_code(200); echo $j; exit; }
    header('Cache-Control: no-store'); http_response_code((int)$code);
    echo json_encode($d,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES); exit;
}
function acSecret(){ $r=acQ('SELECT value FROM ng_settings WHERE key_name=? LIMIT 1',array('_auth_secret'))->fetch(); if(!$r||strlen(trim($r['value']))<32) throw new RuntimeException('no secret'); return trim($r['value']); }
function acToken(){
    if(!empty($_GET['token']))return (string)$_GET['token'];
    $b=acBody(); if(!empty($b['token']))return (string)$b['token'];
    if(!empty($_SERVER['HTTP_X_NG_TOKEN']))return trim($_SERVER['HTTP_X_NG_TOKEN']);
    foreach(array('HTTP_AUTHORIZATION','REDIRECT_HTTP_AUTHORIZATION') as $k) if(!empty($_SERVER[$k])&&preg_match('/Bearer\s+(\S+)/i',$_SERVER[$k],$m))return $m[1];
    if(!empty($_COOKIE['ng_token']))return (string)$_COOKIE['ng_token'];
    return '';
}
function acAuth(){
    $t=acToken(); if($t===''||strpos($t,'.')===false)return null;
    $p=explode('.',$t,2); if(count($p)!==2)return null;
    try{ if(!hash_equals(hash_hmac('sha256',$p[0],acSecret()),$p[1]))return null; }catch(Throwable $e){ return null; }
    $d=json_decode((string)base64_decode(strtr($p[0],'-_','+/')),true);
    if(!is_array($d)||empty($d['u'])||(int)(isset($d['e'])?$d['e']:0)<time())return null;
    return $d['u'];
}
function acSave($k,$v){
    $n=(int)acQ('SELECT COUNT(*) FROM ng_settings WHERE key_name=?',array($k))->fetchColumn();
    if($n>1)acQ('DELETE FROM ng_settings WHERE key_name=? LIMIT '.($n-1),array($k));
    $val=is_array($v)?json_encode($v,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES):(string)$v;
    if($n>=1)acQ('UPDATE ng_settings SET value=? WHERE key_name=?',array($val,$k));
    else acQ('INSERT INTO ng_settings (key_name,value) VALUES (?,?)',array($k,$val));
}
function acCacheFlush(){ $d=__DIR__.'/../cache'; $g=glob($d.'/appcfg_*.json'); if(is_array($g))foreach($g as $f)@unlink($f); }
function acBase(){
    $s=(!empty($_SERVER['HTTPS'])&&$_SERVER['HTTPS']!=='off')||((isset($_SERVER['HTTP_X_FORWARDED_PROTO'])?$_SERVER['HTTP_X_FORWARDED_PROTO']:'')==='https')?'https':'http';
    $h=isset($_SERVER['HTTP_HOST'])?$_SERVER['HTTP_HOST']:'localhost';
    $p=rtrim(str_replace('\\','/',dirname(isset($_SERVER['SCRIPT_NAME'])?$_SERVER['SCRIPT_NAME']:'/api/routes')),'/');
    return $s.'://'.$h.$p;
}
/* ---------------- پشتیبانی: یک منبع مشترک برای سایت، ربات و اپ ---------------- */
/** آیدی/لینک چت مستقیم که مدیر از پنل ثبت می‌کند */
function acChatRaw(){
    $v=trim((string)acGet('support_chat',''));
    if($v==='')$v=trim((string)acGet('support_telegram',''));
    return $v;
}
/** تبدیل آیدی به لینک قابل کلیک (فقط برای یوزرنیم یا لینک کامل) */
function acChatLink($v){
    $v=trim((string)$v);
    if($v==='')return '';
    if(preg_match('#^https?://#i',$v))return $v;
    if(preg_match('#^@?[A-Za-z][A-Za-z0-9_.]{2,63}$#',$v))return 'https://ble.ir/'.ltrim($v,'@');
    return '';
}
/** آیا مقدار، آیدی عددی بله است؟ */
function acChatIsNumeric($v){ return (bool)preg_match('/^\d{4,20}$/',trim((string)$v)); }

/**
 * بلوک پشتیبانی تمیز و یکسان:
 * - آیتم «تلگرام» بدون لینک حذف می‌شود و با لینک به «بله» تغییر نام می‌دهد
 * - آیتم‌های تکراری حذف می‌شوند
 * - «چت مستقیم با پشتیبانی» از تنظیم support_chat اضافه می‌شود
 */
function acSupportCanon($landing){
    $block=(is_array($landing)&&isset($landing['support'])&&is_array($landing['support']))?$landing['support']:array();
    $sub=isset($block['sub'])?trim((string)$block['sub']):'';
    $items=(isset($block['items'])&&is_array($block['items']))?$block['items']:array();
    $out=array();$seen=array();$hours='';
    foreach($items as $it){
        if(!is_array($it))continue;
        $label=trim((string)(isset($it['label'])?$it['label']:''));
        $value=trim((string)(isset($it['value'])?$it['value']:''));
        $href=trim((string)(isset($it['href'])?$it['href']:''));
        if($label==='')continue;
        if(mb_strpos($label,'ساعت')!==false){$hours=$value;}
        if(mb_strpos($label,'تلگرام')!==false){
            if($href==='')continue;            // دکمهٔ بی‌مصرف تلگرام
            $label='بله';
        }
        $key=$label.'|'.$href.'|'.$value;
        if(isset($seen[$key]))continue;
        $seen[$key]=1;
        $out[]=array('icon'=>(string)(isset($it['icon'])?$it['icon']:'chat'),'accent'=>(string)(isset($it['accent'])?$it['accent']:'cyan'),'label'=>$label,'value'=>$value,'href'=>$href);
    }
    $chat=acChatRaw();
    $link=acChatLink($chat);
    // آیتم‌هایی که کارت «چت مستقیم» را تکرار می‌کنند حذف شوند
    $out=array_values(array_filter($out,function($it){ return mb_strpos($it['label'],'چت مستقیم')===false && mb_strpos($it['label'],'آیدی بله')===false; }));
    if($chat!==''&&$link!=='') array_unshift($out,array('icon'=>'chat','accent'=>'cyan','label'=>'چت مستقیم با پشتیبانی','value'=>ltrim($chat,'@'),'href'=>$link));
    elseif(acChatIsNumeric($chat)) array_unshift($out,array('icon'=>'chat','accent'=>'cyan','label'=>'آیدی بله پشتیبانی','value'=>$chat,'href'=>''));
    if($hours===''){
        $hasHours=false;
        foreach($out as $it) if(mb_strpos($it['label'],'ساعت')!==false) $hasHours=true;
        if(!$hasHours) $out[]=array('icon'=>'clock','accent'=>'acid','label'=>'ساعات پاسخ','value'=>'۹ صبح تا ۱۲ شب','href'=>'');
    }
    if($sub==='') $sub='هر ساعت از شبانه‌روز، از طریق بله پاسخ می‌دهیم.';
    if(mb_strpos($sub,'تلگرام')!==false) $sub=trim(preg_replace('/\s*(یا|و)?\s*تلگرام/iu','',$sub));
    return array('sub'=>$sub,'items'=>$out,'hours'=>$hours,'chat'=>$chat,'chatLink'=>$link,'chatNumeric'=>acChatIsNumeric($chat));
}

/** اعلان‌های فعال برای برنامه — همان شکل routes/notices.php تا برنامه یک قالب بشناسد */
/** شناسه‌های دستگاه برای اعلان «دستگاه خاص» */
function acDeviceIds(){
    $ids=array();
    foreach(array('_m','_s','_i','machine','serial','install') as $k){
        $v=trim((string)(isset($_GET[$k])?$_GET[$k]:(isset($_POST[$k])?$_POST[$k]:'')));
        if($v!=='')$ids[]=strtolower($v);
    }
    return $ids;
}

function acNotices(){
    static $cached=null;
    if($cached!==null)return $cached;
    $cached=array();
    try{
        $db=acDb();
        $db->exec("CREATE TABLE IF NOT EXISTS ng_notices (
            id INT AUTO_INCREMENT PRIMARY KEY,
            kind VARCHAR(16) NOT NULL DEFAULT 'text',
            severity VARCHAR(12) NOT NULL DEFAULT 'info',
            title_fa VARCHAR(190) NOT NULL DEFAULT '',
            title_en VARCHAR(190) NOT NULL DEFAULT '',
            body_fa TEXT NULL, body_en TEXT NULL,
            media_kind VARCHAR(8) NOT NULL DEFAULT '',
            media_url VARCHAR(500) NOT NULL DEFAULT '',
            media_sha256 CHAR(64) NOT NULL DEFAULT '',
            payload TEXT NULL,
            audience VARCHAR(16) NOT NULL DEFAULT 'all',
            pinned TINYINT NOT NULL DEFAULT 0,
            active TINYINT NOT NULL DEFAULT 1,
            starts_at INT NULL, expires_at INT NULL,
            created_at INT NOT NULL DEFAULT 0,
            views INT NOT NULL DEFAULT 0
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
        $now=time();
        $st=$db->prepare("SELECT * FROM ng_notices WHERE active=1 AND (starts_at IS NULL OR starts_at<=?) AND (expires_at IS NULL OR expires_at>?) ORDER BY pinned DESC, created_at DESC LIMIT 30");
        $st->execute(array($now,$now));
        foreach($st->fetchAll() as $r){
            $pl=array();
            if(!empty($r['payload'])){ $j=json_decode((string)$r['payload'],true); if(is_array($j))$pl=$j; }
            $cached[]=array(
                'id'=>(int)$r['id'],'kind'=>(string)$r['kind'],'severity'=>(string)$r['severity'],
                'title'=>array('fa'=>(string)$r['title_fa'],'en'=>(string)$r['title_en']),
                'body'=>array('fa'=>(string)$r['body_fa'],'en'=>(string)$r['body_en']),
                'media'=>$r['media_url']!==''?array('kind'=>$r['media_kind']?:'image','url'=>(string)$r['media_url'],'sha256'=>(string)$r['media_sha256']):null,
                'payload'=>$pl,'audience'=>(string)$r['audience'],'pinned'=>(int)$r['pinned']===1,
                'startsAt'=>$r['starts_at']!==null?(int)$r['starts_at']:null,
                'expiresAt'=>$r['expires_at']!==null?(int)$r['expires_at']:null,
                'createdAt'=>(int)$r['created_at']
            );
        }
    }catch(Throwable $e){}
    // اعلان‌های «دستگاه خاص» فقط برای همان دستگاه
    $ids=acDeviceIds();
    $cached=array_values(array_filter($cached,function($n)use($ids){
        if((string)(isset($n['audience'])?$n['audience']:'')!=='device')return true;
        $t=strtolower(trim((string)(isset($n['payload']['target'])?$n['payload']['target']:'')));
        return $t!==''&&in_array($t,$ids,true);
    }));
    return $cached;
}

function acConfig(){
    $brand=acJson('app_brand',array());
    $bot=(string)(isset($brand['bot'])?$brand['bot']:acGet('bot_username','netgozar_bot'));
    $site=(string)(isset($brand['website'])?$brand['website']:acGet('site_url','https://netgozar.top'));
    $plans=acJson('app_plans_override',array());
    if(!count($plans)){
        $plans=array();
        try{
            foreach(acDb()->query('SELECT * FROM ng_plans WHERE enabled=1 ORDER BY sort_order ASC, id ASC')->fetchAll() as $r)
                $plans[]=array('id'=>(int)$r['id'],'name'=>$r['name'],'traffic_gb'=>(float)$r['traffic_gb'],'days'=>(int)$r['days'],'price_toman'=>(int)$r['price_toman'],'badge'=>'','features'=>array('اتصال نامحدود','پشتیبانی','سرورهای اختصاصی'),'sort_order'=>(int)$r['sort_order']);
        }catch(Throwable $e){}
    }
    $core=acJson('app_core',array());
    $coreBlock=null;
    if(!empty($core['sha256'])){
        $coreBlock=array('enabled'=>true,'auto'=>acGet('app_core_auto','1')==='1','version'=>(string)(isset($core['version'])?$core['version']:''),'sha256'=>(string)$core['sha256'],'size'=>(int)(isset($core['size'])?$core['size']:0),'url'=>isset($core['url'])?$core['url']:(acBase().'/core.php?action=get&sha='.$core['sha256']),'added'=>(int)(isset($core['added'])?$core['added']:0));
    }
    $steps=acJson('app_buy_steps',array());
    if(!count($steps))$steps=array(
        array('title'=>'ربات بله را باز کنید','text'=>'با دکمهٔ «باز کردن ربات بله» وارد شوید.'),
        array('title'=>'دستور /start را بزنید','text'=>'یک سریال رایگان با حجم مشخص می‌گیرید.'),
        array('title'=>'پلن بخرید','text'=>'کارت‌به‌کارت کنید و عکس رسید را بفرستید.'),
        array('title'=>'سریال را وارد کنید','text'=>'در بخش اشتراک‌ها فعال کنید تا سرورها اضافه شوند.')
    );
    $landing=acJson('app_landing',array());
    $sup=acSupportCanon($landing);
    if(is_array($landing)){ $landing['support']=array('sub'=>$sup['sub'],'items'=>$sup['items']); }
    // اعلان‌ها همیشه در سه جا برگردانده می‌شوند تا هیچ نسخه‌ای بی‌اعلان نماند
    $__notices=acNotices();
    if(is_array($landing)){ $landing['notices']=$__notices; }
    // ---- سرورهای پیش‌فرض: اگر کاربر سهمیهٔ اختصاصی ندارد، برنامه همین‌ها را
    //      به‌عنوان آخرین راه‌حل اضافه می‌کند تا هرگز بدون لینک نماند. ----
    $__servers=acJson('app_default_servers',array());
    if(!is_array($__servers))$__servers=array();
    // اگر مدیر لینک‌ها را خط‌به‌خط (نه JSON) وارد کرده باشد هم پذیرفته شود
    if(!count($__servers)){
        $__raw=trim((string)acGet('app_default_servers',''));
        if($__raw!==''){
            foreach(preg_split('/[\r\n]+/',$__raw) as $__l){
                $__l=trim($__l);
                if($__l!=='')$__servers[]=$__l;
            }
        }
    }
    if(!count($__servers)){
        try{
            foreach(acDb()->query("SELECT link FROM ng_servers WHERE enabled=1 AND COALESCE(link,'')<>'' ORDER BY sort_order ASC, id ASC LIMIT 50")->fetchAll() as $r){
                $raw=trim((string)$r['link']);
                if($raw==='')continue;
                $dec=json_decode($raw,true);
                if(is_array($dec)){ foreach($dec as $l) if(is_string($l)&&$l!=='')$__servers[]=$l; }
                else $__servers[]=$raw;
            }
        }catch(Throwable $e){}
    }
    $__about=acJson('app_about',array());
    if(!is_array($__about))$__about=array();
    $__about['notices']=$__notices;
    return array(
        'supportChat'=>$sup['chat'],
        'supportChatLink'=>$sup['chatLink'],
        'brand'=>array('name'=>(string)(isset($brand['name'])?$brand['name']:'NetGozar'),'tagline'=>(string)(isset($brand['tagline'])?$brand['tagline']:'تحریم‌شکن امن و بهینه‌ساز بازی'),'website'=>$site,'bot'=>$bot,'botLink'=>(string)(isset($brand['botLink'])?$brand['botLink']:('https://ble.ir/'.ltrim($bot,'@'))),'telegram'=>(string)(isset($brand['telegram'])?$brand['telegram']:acGet('support_telegram','')),'email'=>(string)(isset($brand['email'])?$brand['email']:acGet('support_email','')),'cloudId'=>(string)(isset($brand['cloudId'])?$brand['cloudId']:'cloud-netgozar')),
        'support'=>array('sub'=>$sup['sub'],'items'=>$sup['items']),
        'about'=>$__about,
        // متن‌های حقوقی قابل ویرایش از پنل (حریم خصوصی، شرایط، امنیت)
        'legal'=>acJson('app_legal',array()),
        'plans'=>$plans,
        'payment'=>array('card'=>acGet('card_number',''),'holder'=>acGet('card_holder',''),'note'=>(string)(acJson('app_payment',array())['note'] ?? 'پس از کارت‌به‌کارت، رسید را در ربات بفرستید.'),'pricePerGb'=>(int)acGet('price_per_gb','0'),'minCustomGb'=>(float)acGet('min_custom_gb','1')),
        'buySteps'=>$steps,
        'sanctionSites'=>acJson('app_sanction_sites',array()),
        // حمایت مالی از برنامه — از پنل مدیریت می‌شود
        'donate'=>(function(){
            $d=acJson('app_donate',array());
            if(!is_array($d))$d=array();
            return array(
                'enabled'=>!empty($d['enabled']),
                'title'=>(string)($d['title'] ?? 'حمایت از NetGozar'),
                'text'=>(string)($d['text'] ?? ''),
                'card'=>(string)($d['card'] ?? ''),
                'holder'=>(string)($d['holder'] ?? ''),
                'link'=>(string)($d['link'] ?? ''),
            );
        })(),
        'trial'=>array(
            'gb'=>(float)acGet('trial_traffic_gb', acGet('default_traffic_gb','1')),
            'days'=>(int)acGet('trial_days', acGet('free_serial_days','30')),
            'auto'=>acGet('trial_auto_assign','1')==='1',
        ),
        'servers'=>array_values(array_unique(array_filter($__servers,function($v){return is_string($v)&&$v!=='';}))),
        'subscriptionUrl'=>acGet('app_subscription_url',''),
        'landing'=>$landing,
        'core'=>$coreBlock,
        'latest'=>array('version'=>acGet('app_version','1.4.0'),'url'=>acGet('app_download_url',''),'sha256'=>strtolower(acGet('app_download_sha256','')),'notes'=>acGet('app_release_notes','')),
        // ---- نسخهٔ اندروید (از تنظیمات پنل؛ خالی یعنی همان نسخهٔ عمومی بالا) ----
        'android'=>array(
            'version'=>acGet('android_version', acGet('app_version','1.4.0')),
            'url'=>acGet('android_url', acGet('app_download_url','')),
            'arm64'=>acGet('android_url_arm64', ''),
            'arm32'=>acGet('android_url_arm32', ''),
            'sha256'=>strtolower(acGet('android_sha256', '')),
            'notes'=>acGet('android_notes', acGet('app_release_notes','')),
            'minSdk'=>(int)acGet('android_min_sdk','24')
        ),
        'notices'=>$__notices,
        'serverTime'=>time()
    );
}

acHead();
if((isset($_SERVER['REQUEST_METHOD'])?$_SERVER['REQUEST_METHOD']:'')==='OPTIONS'){http_response_code(204);exit;}
$action=(string)(isset($_GET['action'])?$_GET['action']:'');

if($action==='build'){
    $c=acChatRaw();
    acOut(array('build'=>NG_BUILD,'supportChat'=>$c,'supportChatLink'=>acChatLink($c),'supportNumeric'=>acChatIsNumeric($c)),200,0);
}

if($action==='save'){
    if(!acAuth())acOut(array('error'=>'نیاز به ورود','code'=>'AUTH'),401);
    // سقف ذخیرهٔ تنظیمات تا پنل در برابر ارسال انبوه مقاوم باشد
    try{ require_once __DIR__.'/ratelimit.php'; ngRateLimit('acfg-save:'.ngClientIp(),60,60); }catch(Throwable $e){}
    $in=acBody(); unset($in['token']);
    if(isset($in['landing'])){
        // آینهٔ اعلان‌ها نباید با ذخیرهٔ صفحهٔ سایت پاک شود
        $land=$in['landing'];
        if(is_array($land) && !array_key_exists('notices',$land)){
            $old=acJson('app_landing',array());
            if(is_array($old) && array_key_exists('notices',$old))$land['notices']=$old['notices'];
        }
        acSave('app_landing',$land);
    }
    if(isset($in['about']) && is_array($in['about']) && !array_key_exists('notices',$in['about'])){
        $oldAbout=acJson('app_about',array());
        if(is_array($oldAbout) && array_key_exists('notices',$oldAbout))$in['about']['notices']=$oldAbout['notices'];
    }
    $map=array('brand'=>'app_brand','about'=>'app_about','legal'=>'app_legal','support'=>'app_support','payment'=>'app_payment','buySteps'=>'app_buy_steps','plans'=>'app_plans_override','sanctionSites'=>'app_sanction_sites','servers'=>'app_default_servers','donate'=>'app_donate');
    foreach($map as $k=>$key) if(array_key_exists($k,$in))acSave($key,$in[$k]);
    // هدیهٔ نصب: حجم و مدت
    if(isset($in['trial']) && is_array($in['trial'])){
        if(isset($in['trial']['gb'])) acSave('trial_traffic_gb',(string)max(0,(float)$in['trial']['gb']));
        if(isset($in['trial']['days'])) acSave('trial_days',(string)max(1,(int)$in['trial']['days']));
    }
    // نسخهٔ اندروید: هر فیلد در تنظیمات جدا ذخیره می‌شود
    if(isset($in['android']) && is_array($in['android'])){
        $an=$in['android'];
        $pairs=array('version'=>'android_version','url'=>'android_url','arm64'=>'android_url_arm64','arm32'=>'android_url_arm32','notes'=>'android_notes','minSdk'=>'android_min_sdk','sha256'=>'android_sha256');
        foreach($pairs as $from=>$key) if(array_key_exists($from,$an)) acSave($key,(string)$an[$from]);
    }
    acCacheFlush();
    acOut(array('success'=>true,'config'=>acConfig()));
}
acOut(acConfig(),200,45);