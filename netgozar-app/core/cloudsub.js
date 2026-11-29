// core/cloudsub.js — همگام‌سازی سرورها از اشتراک ابری NetGozar
const logger = require('./logger');
const store = require('./store');
const license = require('./license');
const subs = require('./subscriptions');

const CLOUD_ID = 'cloud-netgozar';

async function sync(sendFn) {
  const send = sendFn || logger.send;
  if (!license.hasSerial()) throw new Error('اول سریال را فعال کن.');
  const st = await license.getStatus(true);
  if (!st.active) throw new Error(st.reason || 'سریال فعال نیست.');

  const res = await license.fetchCloudSubscription();
  if (res.blocked || !res.links.length) {
    const c = store.load();
    c.servers = c.servers.filter(s => s.subId !== CLOUD_ID);
    if (!c.servers.find(s => s.id === c.activeServerId)) c.activeServerId = c.servers[0]?.id || null;
    store.save(c);
    send('config:changed', c);
    send('cloud:sync', { ok: false, count: 0, note: res.note || 'سروری در دسترس نیست' });
    throw new Error(res.note || 'حجم تمام شده یا سرور فعالی وجود ندارد.');
  }

  const c = store.load();
  const keep = new Map(c.servers.filter(s => s.subId === CLOUD_ID).map(s => [s.raw, s]));
  const imported = [];
  for (const l of res.links) {
    try {
      const s = subs.parseLink(l);
      s.subId = CLOUD_ID;
      const prev = keep.get(l);
      if (prev) { s.id = prev.id; s.favorite = prev.favorite; s.group = prev.group; if (prev.customName) { s.name = prev.name; s.customName = true; } }
      imported.push(s);
    } catch {}
  }
  if (!imported.length) throw new Error('کانفیگ معتبری دریافت نشد.');

  c.servers = [...c.servers.filter(s => s.subId !== CLOUD_ID), ...imported];
  if (!c.activeServerId || !c.servers.find(s => s.id === c.activeServerId)) c.activeServerId = imported[0].id;

  const i = res.info || {};
  const cloudSub = {
    id: CLOUD_ID, name: 'اشتراک NetGozar', url: license.subUrl(), auto: true, intervalHours: 1,
    lastUpdate: Date.now(), count: imported.length, cloud: true,
    info: { upload: i.upload || 0, download: i.download || 0, total: i.total || 0, expire: i.expire || 0 }
  };
  c.subscriptions = [...(c.subscriptions || []).filter(s => s.id !== CLOUD_ID), cloudSub];
  store.save(c);

  logger.log('success', `اشتراک ابری همگام شد: ${imported.length} سرور.`);
  send('config:changed', c);
  send('cloud:sync', { ok: true, count: imported.length, info: cloudSub.info });
  return { count: imported.length, info: cloudSub.info };
}

function removeCloud() {
  const c = store.load();
  c.servers = c.servers.filter(s => s.subId !== CLOUD_ID);
  c.subscriptions = (c.subscriptions || []).filter(s => s.id !== CLOUD_ID);
  if (!c.servers.find(s => s.id === c.activeServerId)) c.activeServerId = c.servers[0]?.id || null;
  store.save(c);
  logger.send('config:changed', c);
  return true;
}

module.exports = { sync, removeCloud, CLOUD_ID };