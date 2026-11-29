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
    return array(
        'brand'=>array('name'=>(string)(isset($brand['name'])?$brand['name']:'NetGozar'),'tagline'=>(string)(isset($brand['tagline'])?$brand['tagline']:'تحریم‌شکن امن و بهینه‌ساز بازی'),'website'=>$site,'bot'=>$bot,'botLink'=>(string)(isset($brand['botLink'])?$brand['botLink']:('https://ble.ir/'.ltrim($bot,'@'))),'telegram'=>(string)(isset($brand['telegram'])?$brand['telegram']:acGet('support_telegram','')),'email'=>(string)(isset($brand['email'])?$brand['email']:acGet('support_email','')),'cloudId'=>(string)(isset($brand['cloudId'])?$brand['cloudId']:'cloud-netgozar')),
        'support'=>acJson('app_support',array()),
        'about'=>acJson('app_about',array()),
        'plans'=>$plans,
        'payment'=>array('card'=>acGet('card_number',''),'holder'=>acGet('card_holder',''),'note'=>(string)(acJson('app_payment',array())['note'] ?? 'پس از کارت‌به‌کارت، رسید را در ربات بفرستید.'),'pricePerGb'=>(int)acGet('price_per_gb','0'),'minCustomGb'=>(float)acGet('min_custom_gb','1')),
        'buySteps'=>$steps,
        'sanctionSites'=>acJson('app_sanction_sites',array()),
        'landing'=>acJson('app_landing',array()),
        'core'=>$coreBlock,
        'latest'=>array('version'=>acGet('app_version','1.4.0'),'url'=>acGet('app_download_url',''),'sha256'=>strtolower(acGet('app_download_sha256','')),'notes'=>acGet('app_release_notes','')),
        'serverTime'=>time()
    );
}

acHead();
if((isset($_SERVER['REQUEST_METHOD'])?$_SERVER['REQUEST_METHOD']:'')==='OPTIONS'){http_response_code(204);exit;}
$action=(string)(isset($_GET['action'])?$_GET['action']:'');

if($action==='save'){
    if(!acAuth())acOut(array('error'=>'نیاز به ورود','code'=>'AUTH'),401);
    $in=acBody(); unset($in['token']);
    if(isset($in['landing']))acSave('app_landing',$in['landing']);
    $map=array('brand'=>'app_brand','about'=>'app_about','support'=>'app_support','payment'=>'app_payment','buySteps'=>'app_buy_steps','plans'=>'app_plans_override','sanctionSites'=>'app_sanction_sites');
    foreach($map as $k=>$key) if(array_key_exists($k,$in))acSave($key,$in[$k]);
    acCacheFlush();
    acOut(array('success'=>true,'config'=>acConfig()));
}
acOut(acConfig(),200,45);