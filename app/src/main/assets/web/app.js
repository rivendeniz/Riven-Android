/**
 * Riven Launcher - Main Application (Android Adapted)
 * Adapted from Riven Launcher for Android with WebView
 */

'use strict';

// Check if running in Android WebView
const isAndroid = typeof RivenAndroid !== 'undefined';

// Global state
let S = {
  status: 'Bağlanıyor...',
  progress: 0,
  running: [],
  preparing: null,
  account: { name: 'Oyuncu', mode: 'offline' }
};

let logIdx = 0;
const logLines = [];
let lastKey = '';
let pollTimer = null;
let consoleEl = null;
const CACHE = { instances: [] };
let currentRoute = { name: 'home' };
let routeSeq = 0;
let lastRendered = null;
let RAIL_OPEN = false;
const railN = () => Math.min(6, Math.max(2, Math.floor((innerHeight - 440) / 54)));
let RAIL_PREVIEW = railN();
let railResizeT;
let B = { source: 'modrinth', q: '', type: 'mod', instance: null, sort: 'relevance', mc: '', offset: 0, hits: [], total: 0, seq: 0, ui: null, timer: null, cf: { configured: false } };

// Token from meta tag
const TOKEN = document.querySelector('meta[name="riven-token"]')?.content || '';

// Colors for instance gradients
const COLORS = [
  ['#facc15', '#f59e0b'],
  ['#60a5fa', '#2563eb'],
  ['#f472b6', '#a855f7'],
  ['#fb7185', '#e11d48'],
  ['#34d399', '#059669'],
  ['#a78bfa', '#6d28d9'],
  ['#fb923c', '#ea580c'],
  ['#22d3ee', '#0891b2']
];
const grad = (i) => `linear-gradient(135deg, ${COLORS[i % 8][0]}, ${COLORS[i % 8][1]})`;
const cvars = (i) => `--c1:${COLORS[i % 8][0]};--c2:${COLORS[i % 8][1]}`;

// Types
const TYPES = {
  mods: { label: 'Modlar', ptype: 'mod' },
  resourcepacks: { label: 'Resource Pack', ptype: 'resourcepack' },
  shaders: { label: 'Shader', ptype: 'shader' },
  worlds: { label: 'Dünyalar', ptype: 'world' },
};

// Icons
const ICONS = {
  home: '<path d="M3 11l9-8 9 8v9a2 2 0 0 1-2 2h-4v-6H9v6H5a2 2 0 0 1-2-2z"/>',
  compass: '<circle cx="12" cy="12" r="9"/><path d="M15.5 8.5l-2 5-5 2 2-5z"/>',
  terminal: '<path d="M4 17l6-5-6-5M12 19h8"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21c0-4 4-6 8-6s8 2 8 6"/>',
  play: '<path d="M7 4l13 8-13 8z"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  folder: '<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>',
  trash: '<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>',
  gear: '<circle cx="12" cy="12" r="3"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2"/>',
  download: '<path d="M12 4v11M7 11l5 5 5-5M5 20h14"/>',
  check: '<path d="M5 12l5 5 9-10"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-4-4"/>',
  back: '<path d="M15 5l-7 7 7 7"/>',
  bolt: '<path d="M13 2L4 14h7l-1 8 9-12h-7z"/>',
  link: '<path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1"/>',
  upload: '<path d="M12 16V5M7 9l5-5 5 5M5 20h14"/>',
  package: '<path d="M21 8l-9-5-9 5v8l9 5 9-5zM3 8l9 5 9-5M12 13v8"/>',
  gamepad: '<rect x="2.5" y="7" width="19" height="11" rx="4"/><path d="M7.5 10.5v4M5.5 12.5h4"/><circle cx="15.5" cy="11.5" r="1" fill="currentColor" stroke="none"/><circle cx="18" cy="13.8" r="1" fill="currentColor" stroke="none"/>',
  globe: '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c3 3.2 3 14.8 0 18M12 3c-3 3.2-3 14.8 0 18"/>',
  key: '<circle cx="8" cy="15" r="4"/><path d="M11 12l9-9M16 7l3 3M14 9l2 2"/>',
  copy: '<rect x="8" y="8" width="12" height="12" rx="2"/><path d="M16 8V5a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h3"/>',
  external: '<path d="M14 4h6v6M20 4l-9 9"/><path d="M18 13v5a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h5"/>',
};

const INSTANCE_ICONS = {
  diamond: '<path d="M12 3L19 9L12 21L5 9Z"/><path d="M5 9H19M9 3L12 9L15 3" stroke-width="1.4"/>',
  star: '<path d="M12 2l2.9 6.6 7.1.6-5.4 4.7 1.7 7-6.3-3.9L5.7 21l1.7-7-5.4-4.7 7.1-.6z"/>',
  heart: '<path d="M12 21s-7.5-4.6-10-9.3C.6 8.1 2.6 5 6 5c2 0 3.5 1.1 4.3 2.4C11 6.1 12.5 5 14.5 5c3.4 0 5.4 3.1 4 6.7C19.5 16.4 12 21 12 21z"/>',
  sword: '<path d="M4 20L15 9M13 3l6 6-2.3 2.3-6-6zM4 20l-1.5 1.5M9 15l-2-2" stroke-width="2"/>',
  shield: '<path d="M12 2l8 3v6c0 5-3.4 8.7-8 11-4.6-2.3-8-6-8-11V5z"/>',
  skull: '<circle cx="12" cy="10" r="7"/><circle cx="9" cy="10" r="1.3" fill="#000" stroke="none"/><circle cx="15" cy="10" r="1.3" fill="#000" stroke="none"/><path d="M9 20h6l-1 2h-4z"/>',
  potion: '<path d="M10 2h4v4l3 4v9a2 2 0 01-2 2h-6a2 2 0 01-2-2v-9l3-4z" /><path d="M9 10h6" stroke-width="1.4"/>',
  chest: '<rect x="3" y="9" width="18" height="11" rx="2"/><path d="M3 13h18M10 9V6a2 2 0 012-2 2 2 0 012 2v3" stroke-width="1.6"/>',
  bolt: '<path d="M13 2L4 14h7l-1 8 9-12h-7z"/>',
  compass: '<circle cx="12" cy="12" r="9"/><path d="M15.5 8.5l-2 5-5 2 2-5z"/>',
  pickaxe: '<path d="M3 8c5-5 13-5 18 0-5 2-7 2-10 5l-3 3-2-2 3-3c3-3 3-5 5-10M6 15l3 3-3 4-4-4z" stroke-width="1.6"/>',
  anvil: '<path d="M5 8h4l2-3h2l2 3h4l2 3H3zM9 11h6v3H9z"/><rect x="8" y="14" width="8" height="3" rx="1"/>',
};
const ICON_KEYS = Object.keys(INSTANCE_ICONS);

// Navigation
const NAV = [
  ['home', 'home', 'Ana Sayfa'],
  ['browse', 'compass', 'Keşfet'],
  ['console', 'terminal', 'Konsol'],
  ['afk', 'gamepad', 'Parkur'],
  ['account', 'user', 'Hesap'],
  ['settings', 'gear', 'Ayarlar']
];

// Theme colors
const THEMES = {
  aqua: ['Turkuaz', '#22d3ee'],
  green: ['Yeşil', '#22c55e'],
  blue: ['Mavi', '#3b82f6'],
  purple: ['Mor', '#a855f7'],
  pink: ['Pembe', '#ec4899'],
  orange: ['Turuncu', '#f97316'],
  red: ['Kırmızı', '#ef4444']
};

// DOM helpers
const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

function h(tag, props, ...kids) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (k === 'class') el.className = v;
    else if (k === 'style') el.style.cssText = v;
    else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else if (v === true) el.setAttribute(k, '');
    else if (v !== false && v != null) el.setAttribute(k, (k === 'title' || k === 'placeholder') ? i18n.tr(String(v)) : v);
  }
  for (const kid of kids.flat(Infinity)) {
    if (kid == null || kid === false) continue;
    el.append(kid.nodeType ? kid : document.createTextNode(i18n.tr(String(kid))));
  }
  return el;
}

// Toast notifications
function toast(msg, type = 'ok') {
  const t = h('div', { class: 'toast' + (type === 'error' ? ' error' : '') }, msg);
  $('#toasts').append(t);
  setTimeout(() => t.remove(), type === 'error' ? 6500 : 3500);
}

// Modal dialog
function openModal(title, content, actions = []) {
  const onKey = (e) => { if (e.key === 'Escape') close(); };
  const close = () => { backdrop.remove(); document.removeEventListener('keydown', onKey); };
  const backdrop = h('div', { class: 'backdrop', onmousedown: (e) => { if (e.target === backdrop) close(); } },
    h('div', { class: 'modal' }, h('h3', {}, title), content,
      actions.length ? h('div', { class: 'modal-actions' }, actions.map((a) =>
        h('button', { class: 'btn ' + (a.cls || ''), onclick: () => a.fn(close) }, a.label))) : null));
  document.addEventListener('keydown', onKey);
  $('#modal-root').append(backdrop);
  return close;
}

// Confirm dialog
function confirmDialog(text, okLabel = 'Evet') {
  return new Promise((resolve) => {
    openModal('Emin misin?', h('p', { class: 'muted' }, text), [
      { label: 'Vazgeç', fn: (close) => { close(); resolve(false); } },
      { label: okLabel, cls: 'danger', fn: (close) => { close(); resolve(true); } },
    ]);
  });
}

// API function
async function api(path, opts = {}) {
  const res = await fetch('/api' + path, {
    method: opts.method || 'GET',
    headers: { 'X-Riven-Token': TOKEN, 'Content-Type': 'application/json' },
    body: opts.body ? JSON.stringify(opts.body) : undefined,
    keepalive: !!opts.keepalive,
  });
  let data = {};
  try { data = await res.json(); } catch (_) {}
  if (!res.ok) throw new Error(data.error || 'Hata ' + res.status);
  return data;
}

// Icon helper
function icon(name, size = 20, fill = false) {
  const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  s.setAttribute('viewBox', '0 0 24 24');
  s.setAttribute('width', size);
  s.setAttribute('height', size);
  s.setAttribute('class', 'ic' + (fill ? ' fill' : ''));
  s.innerHTML = ICONS[name];
  return s;
}

// Initial letter
const initial = (name) => ([...String(name).trim()][0] || '?').toUpperCase();
const hashColor = (s) => [...String(s)].reduce((a, c) => a + c.charCodeAt(0), 0) % 8;
const fmtNum = (n) => (n >= 1e6 ? (n / 1e6).toFixed(1) + 'M' : n >= 1e3 ? (n / 1e3).toFixed(1) + 'K' : String(n));
const loaderName = (l) => (l === 'fabric' ? 'Fabric' : l === 'forge' ? 'Forge' : l === 'optifine' ? 'OptiFine' : 'Vanilla');
const hasMods = (inst) => !!inst && (inst.loader === 'fabric' || inst.loader === 'forge');
const capitalize = (t) => String(t).charAt(0).toUpperCase() + String(t).slice(1);

// Apply theme
let currentTheme = '';
let currentAccent = '';
function applyTheme(name, accent) {
  currentTheme = (THEMES[name] || name === 'custom') ? name : 'aqua';
  document.documentElement.setAttribute('data-theme', currentTheme);
  applyAccent(currentTheme === 'custom' && /^#[0-9a-f]{6}$/i.test(accent || '') ? accent : '');
}

function applyAccent(color) {
  currentAccent = color || '';
  document.documentElement.style.setProperty('--accent', color || '');
}

// Append to console
function appendConsole(text) {
  if (!consoleEl || !consoleEl.isConnected) return;
  const nearBottom = consoleEl.scrollHeight - consoleEl.scrollTop - consoleEl.clientHeight < 80;
  consoleEl.append(document.createTextNode(text));
  if (nearBottom) consoleEl.scrollTop = consoleEl.scrollHeight;
}

// Update bar
function renderUpdateBar(u) {
  let bar = document.getElementById('update-bar');
  const active = u && ['downloading', 'waiting', 'installing', 'available', 'error', 'ready'].includes(u.state);
  if (!active) { if (bar) bar.remove(); return; }
  if (!bar) { bar = h('div', { id: 'update-bar', class: 'update-bar' }); document.body.append(bar); }
  const pct = Math.round((u.progress || 0) * 100);
  const en = i18n.getLang() === 'en';
  const text = u.state === 'downloading' ? (en ? `Downloading new version ${u.version}... ${pct}%` : `Yeni sürüm ${u.version} indiriliyor... %${pct}`)
    : u.state === 'installing' ? (en ? `Installing version ${u.version}, launcher will restart...` : `Sürüm ${u.version} kuruluyor, launcher yeniden başlatılacak...`)
    : u.state === 'ready' ? (en ? `Version ${u.version} downloaded. Tap Install.` : `Sürüm ${u.version} indirildi. Kurmak için Kur'a bas.`)
    : u.state === 'waiting' ? (en ? `Version ${u.version} ready, will update when game closes.` : `Sürüm ${u.version} hazır, oyun kapanınca güncellenecek.`)
    : u.state === 'error' ? (en ? `Auto-update failed: ${u.message || 'unknown error'} (retry in 5 min)` : `Otomatik güncelleme başarısız: ${u.message || 'bilinmeyen hata'} (5 dk sonra tekrar)`)
    : (en ? `New version ${u.version} available.` : (u.message || `Yeni sürüm ${u.version} mevcut.`));
  const key = [u.state, pct, u.version, u.message, i18n.getLang()].join('|');
  if (bar.dataset.k === key) return;
  bar.dataset.k = key;
  bar.textContent = '';
  bar.append(h('span', {}, text));
  if (u.state === 'ready') bar.append(h('button', { class: 'btn small', style: 'margin-left:12px', onclick: async () => { try { await api('/update/install', { method: 'POST' }); } catch (e) { toast(e.message, 'error'); } } }, en ? 'Install' : 'Kur'));
  if (u.state === 'downloading') bar.append(h('i', { style: `width:${pct}%` }));
}

// Poll state
async function pollOnce() {
  if (document.hidden) return;
  try {
    const s = await api('/state?since=' + logIdx);
    S = s;
    logIdx = s.log_idx;
    if (s.crash) crashModal(s.crash);
    if (s.lang && s.lang !== i18n.getLang()) i18n.setLang(s.lang, false);
    if (s.theme && (s.theme !== currentTheme || (s.theme === 'custom' && s.accent !== currentAccent))) applyTheme(s.theme, s.accent);
    for (const l of s.logs) {
      logLines.push(l.t);
      if (logLines.length > 3000) logLines.shift();
    }
    if (s.logs.length) appendConsole(s.logs.map((l) => l.t).join('\n') + '\n');
    renderStatus();
    renderTopbar();
    renderUpdateBar(s.update);
    const key = JSON.stringify([s.running, s.preparing]);
    if (key !== lastKey) {
      const first = lastKey === '';
      lastKey = key;
      renderRail();
      if (!first && ['home', 'instance'].includes(currentRoute.name)) route();
    }
  } catch (_) {
    S.status = 'Bağlantı kesildi';
    renderStatus();
  }
}

function schedulePoll() {
  clearTimeout(pollTimer);
  pollTimer = setTimeout(async () => {
    await pollOnce();
    schedulePoll();
  }, (S.preparing || S.running.length) ? 600 : 2000);
}

// Crash modal
let crashShown = '', crashClose = null;
function crashModal(c) {
  const key = `${c.instance_id}|${c.at}`;
  if (crashShown === key) return;
  crashShown = key;
  if (crashClose) { try { crashClose(); } catch (_) {} }
  const rows = [
    h('p', {}, h('b', {}, c.title || 'Bilinmeyen sorun')),
    h('p', { class: 'muted' }, c.detail || 'Oyun beklenmedik biçimde kapandı.'),
  ];
  if (c.advice) rows.push(h('p', { class: 'crash-advice' }, icon('bolt', 14), h('span', {}, c.advice)));
  rows.push(h('div', { class: 'crash-meta' },
    h('span', {}, 'Instance: ', h('b', {}, c.name || c.instance_id)),
    h('span', {}, 'Çıkış kodu: ', h('b', {}, String(c.rc))),
    c.mods ? h('span', {}, h('b', {}, String(c.mods)), ' mod') : null,
    c.ram ? h('span', {}, h('b', {}, c.ram + ' MB'), ' RAM') : null));
  if (c.detail_log) rows.push(h('details', { class: 'crash-more' },
    h('summary', {}, 'Teknik detaylar'), h('pre', { class: 'crash-log' }, c.detail_log)));
  const dismiss = (close) => { close(); api('/crash/dismiss', { method: 'POST' }).catch(() => {}); };
  const actions = [
    { label: 'Klasörü aç', fn: () => api(`/instances/${c.instance_id}/folder`, { method: 'POST' }).catch(() => {}) },
    { label: c.fix ? 'Şimdi değil' : 'Kapat', fn: dismiss },
  ];
  if (c.fix) actions.push({ label: c.fix.label || 'Evet, otomatik düzelt', cls: 'primary', fn: async (close) => {
    close();
    try {
      await api(`/instances/${c.instance_id}/crash/fix`, { method: 'POST', body: { action: c.fix.action } });
      toast('Düzeltme uygulandı, oyun yeniden başlatılıyor…');
    } catch (e) { toast(e.message, 'error'); }
    pollOnce();
  } });
  crashClose = openModal(c.fix ? 'Oyun çöktü — sorunu otomatik düzelteyim mi?' : 'Oyun çöktü', rows, actions);
}

// Status bar
function buildStatusbar() {
  $('#statusbar').replaceChildren(
    h('span', { id: 'sb-dot', class: 'dot' }), h('span', { id: 'sb-text' }, 'Hazır'),
    h('div', { class: 'bar' }, h('div', { class: 'fill', id: 'sb-fill' })), h('span', { id: 'sb-run' }));
}

function renderStatus() {
  $('#sb-text').textContent = i18n.tr(S.status);
  $('#sb-fill').style.width = Math.round((S.progress || 0) * 100) + '%';
  $('#sb-dot').className = 'dot' + ((S.running.length || S.preparing) ? ' on' : '');
  $('#sb-run').textContent = S.running.length ? `${S.running.length} oyun açık` : '';
}

// Topbar
let whoKey = '';
function renderTopbar() {
  const a = S.account || {};
  const greet = document.getElementById('home-greet');
  if (greet) greet.textContent = `Merhaba, ${a.name || 'Oyuncu'}`;
  const key = `${a.name}|${a.mode}|${S.app_version || ''}|${typeof skinRev === 'undefined' ? 0 : skinRev}`;
  const bar = $('#topbar');
  if (key === whoKey && bar.children.length) return;
  whoKey = key;
  bar.replaceChildren(
    h('button', { class: 'who', title: 'Hesap ayarları', onclick: () => { location.hash = '#/account'; } },
      h('span', { class: 'mini' }, skinHead(skinFor(a.name || ''), 26)), h('span', {}, a.name || 'Oyuncu')),
    h('button', { class: 'fps-btn', title: '1.21.11 için en iyi FPS modlarını otomatik kur', onclick: fpsBoost },
      icon('bolt', 15, true), 'FPS'),
    ...(S.app_version ? [h('span', { class: 'ver-tag', title: 'Launcher sürümü' }, 'v' + S.app_version)] : []));
}

// Skin helpers
const skinHead = (name, size) => {
  const s = h('img', { class: 'skin-head', src: `https://mc-heads.net/avatar/${name}/${size}`, alt: '' });
  s.onerror = () => s.src = `https://crafatar.com/avatars/${name}?size=${size}&default=MHF_Steve`;
  return s;
};

const skinFor = (name) => name;

// FPS Boost
async function fpsBoost() {
  try {
    await api('/fps-boost', { method: 'POST' });
    toast('FPS artırıcı modlar indiriliyor...');
  } catch (e) { toast(e.message, 'error'); }
}

// Parse hash
function parseHash() {
  const raw = location.hash.replace(/^#\/?/, '');
  const [path, qstr = ''] = raw.split('?');
  const parts = path.split('/');
  return { name: parts[0] || 'home', arg: parts[1], q: Object.fromEntries(new URLSearchParams(qstr)) };
}

// Routing
async function route() {
  currentRoute = parseHash();
  if (!['browse', 'project'].includes(currentRoute.name)) B.appliedHash = null;
  const my = ++routeSeq;
  const view = $('#view');
  const top = view.scrollTop;
  if (currentRoute.name !== 'afk') AFKGame.stop();
  renderRail();
  consoleEl = null;
  let nodes;
  try {
    switch (currentRoute.name) {
      case 'home': nodes = await pageHome(); break;
      case 'instance': nodes = await pageInstance(currentRoute.arg); break;
      case 'browse': nodes = await pageBrowse(currentRoute.q); break;
      case 'project': nodes = await pageProject(currentRoute.arg, currentRoute.q); break;
      case 'console': nodes = pageConsole(); break;
      case 'afk': nodes = AFKGame.page(); break;
      case 'account': nodes = await pageAccount(); break;
      case 'settings': nodes = pageSettings(); break;
      default: location.hash = '#/home'; return;
    }
  } catch (e) {
    nodes = h('div', { class: 'panel empty' }, h('h3', {}, 'Bir şeyler ters gitti'), h('p', { class: 'muted' }, e.message));
  }
  if (my !== routeSeq) return;
  const navigated = location.hash !== lastRendered;
  lastRendered = location.hash;
  view.classList.remove('enter');
  if (navigated) {
    view.classList.add('enter');
    setTimeout(() => view.classList.remove('enter'), 900);
  }
  view.replaceChildren(...[nodes].flat(Infinity).filter((n) => n != null && n !== false));
  view.scrollTop = navigated ? 0 : top;
}

// Load instances
async function loadInstances() {
  const res = await api('/instances');
  CACHE.instances = res.instances;
  renderRail();
  return res.instances;
}

// Rail
function railInstButtons() {
  const activeId = currentRoute.name === 'instance' ? currentRoute.arg : null;
  const list = RAIL_OPEN ? CACHE.instances : CACHE.instances.slice(0, RAIL_PREVIEW);
  return list.map((inst) =>
    h('button', { class: 'rail-inst' + (inst.id === activeId ? ' active' : '') + (inst.custom_icon ? ' has-img' : ''), title: `${inst.name} • ${inst.mc_version}`, style: `background:${grad(inst.color)}`, onclick: () => { location.hash = '#/instance/' + inst.id; } },
    instanceGlyph(inst, 44), S.running.includes(inst.id) ? h('span', { class: 'live' }) : null));
}

function toggleRail() {
  RAIL_OPEN = !RAIL_OPEN;
  const rail = $('#rail');
  rail.classList.toggle('expanded', RAIL_OPEN);
  const box = rail.querySelector('.rail-instances');
  box.replaceChildren(...railInstButtons());
  box.scrollTop = 0;
  const t = rail.querySelector('.rail-toggle');
  if (t) t.title = RAIL_OPEN ? 'Küçült' : 'Tüm instance\'ları göster';
}

function renderRail() {
  if (CACHE.instances.length <= RAIL_PREVIEW) RAIL_OPEN = false;
  const prev = $('#rail .rail-instances');
  const prevTop = prev ? prev.scrollTop : 0;
  $('#rail').classList.toggle('expanded', RAIL_OPEN);
  $('#rail').replaceChildren(...[
    h('button', { class: 'logo', title: 'Ana sayfa', onclick: () => { location.hash = '#/home'; } }, h('img', { src: '/favicon-512.png', alt: 'Riven', class: 'logo-img', draggable: 'false' })),
    h('div', { class: 'rail-sep' }),
    h('div', { class: 'rail-instances' }, railInstButtons()),
    h('button', { class: 'rail-add', title: 'Yeni instance oluştur', onclick: newInstanceModal }, icon('plus', 20)),
    CACHE.instances.length > RAIL_PREVIEW ? h('button', { class: 'rail-toggle', title: RAIL_OPEN ? 'Küçült' : 'Tüm instance\'ları göster', onclick: toggleRail }, h('i')) : null,
    h('div', { class: 'rail-bottom' }, NAV.map(([name, ic, label]) => h('button', { class: 'rail-btn' + (currentRoute.name === name ? ' active' : ''), title: label, onclick: () => { location.hash = '#/' + name; } }, icon(ic, 21))))
  ].filter(Boolean));
  if (RAIL_OPEN) $('#rail .rail-instances').scrollTop = prevTop;
}

// Instance glyph
function instanceGlyph(inst, size) {
  if (inst.custom_icon) {
    return h('img', { class: 'tile-img', src: `/instance-icon/${inst.id}.png?v=${inst.icon_rev || 0}`, alt: '', style: `width:${size}px;height:${size}px` });
  }
  const svg = icon('bolt', Math.round(size * 0.52), true);
  svg.innerHTML = INSTANCE_ICONS[inst.icon_key] || INSTANCE_ICONS.diamond;
  svg.style.color = 'rgba(255,255,255,.95)';
  svg.style.filter = 'drop-shadow(0 2px 3px rgba(0,0,0,.35))';
  return svg;
}

// Art
function art(inst, extra, size = 64) {
  return h('div', { class: 'tile-art' + (inst.custom_icon ? ' has-img' : ''), style: `background:${grad(inst.color)};${cvars(inst.color)}` }, instanceGlyph(inst, size), extra);
}

// Stats
function stat(label, value) {
  return h('div', { class: 'stat' }, h('div', { class: 'stat-l' }, label), h('div', { class: 'stat-v' }, String(value)));
}

function heroStats(inst) {
  return h('div', { class: 'stats' }, stat('Sürüm', inst.mc_version), stat('Loader', loaderName(inst.loader)), hasMods(inst) ? stat('Mod', inst.counts.mods) : null, stat('RAM', `${(inst.ram / 1024).toFixed(1).replace('.0', '')} GB`), stat('Son oyun', timeAgo(inst.last_played)));
}

// Tile
function tile(inst) {
  const st = playState(inst);
  const play = h('button', { class: 'tile-play', title: st.label, disabled: st.disabled, onclick: (e) => { e.stopPropagation(); launch(inst.id); } }, icon('play', 18, true));
  return h('div', { class: 'tile', style: cvars(inst.color), onclick: () => { location.hash = '#/instance/' + inst.id; } }, art(inst, play), h('div', { class: 'tile-name' }, inst.name), h('div', { class: 'tile-meta' }, `${inst.mc_version} • ${loaderName(inst.loader)} • ${inst.counts.mods} mod`));
}

function newTile() {
  return h('div', { class: 'tile new', onclick: newInstanceModal }, h('div', { class: 'tile-art' }, '+'), h('div', { class: 'tile-name' }, 'Yeni instance'), h('div', { class: 'tile-meta' }, 'Farklı modlarla ayrı bir dünya'));
}

// Play state
function playState(inst) {
  if (S.mobile) return { label: 'Mobilde oynanamaz', disabled: true };
  if (S.running.includes(inst.id)) return { label: 'Çalışıyor', disabled: true };
  if (S.preparing === inst.id) return { label: 'Hazırlanıyor…', disabled: true };
  if (S.preparing) return { label: 'Meşgul', disabled: true };
  return { label: 'Oyna', disabled: false };
}

// Launch
async function launch(id, repair = false, quickPlayServer = '') {
  try {
    await api(`/instances/${id}/launch`, { method: 'POST', body: { repair, quick_play_server: quickPlayServer } });
    toast('Başlatılıyor…');
    await pollOnce();
  } catch (e) { toast(e.message, 'error'); }
}

// Connect server
async function connectServer(id, address) {
  if (!address) return;
  await launch(id, false, address);
}

// Copy server address
async function copyServerAddress(address) {
  try { await navigator.clipboard.writeText(address); toast('Sunucu adresi kopyalandı'); }
  catch (_) { openModal('Sunucu adresi', h('div', { class: 'notice' }, address), [{ label: 'Kapat', fn: (c) => c() }]); }
}

// Add server modal
function addServerModal(id) {
  const name = h('input', { class: 'input', placeholder: 'Sunucu adı', maxlength: 64 });
  const address = h('input', { class: 'input', placeholder: 'play.example.com veya adres:25565', maxlength: 255 });
  openModal('Sunucu ekle', h('div', { class: 'form-col' }, h('label', { class: 'lbl' }, 'Sunucu adı', name), h('label', { class: 'lbl' }, 'Sunucu adresi', address)), [{ label: 'Vazgeç', fn: (c) => c() }, { label: 'Oyuna ekle', cls: 'primary', fn: async (c) => { try { await api(`/instances/${id}/servers/add`, { method: 'POST', body: { name: name.value, address: address.value } }); c(); toast('Sunucu Minecraft listene eklendi'); route(); } catch (e) { toast(e.message, 'error'); } } }]);
}

// Play button
function playButton(inst, big) {
  const st = playState(inst);
  return h('button', { class: 'btn primary' + (big ? ' big' : ''), disabled: st.disabled, onclick: () => launch(inst.id) }, icon('play', big ? 20 : 16, true), st.label);
}

// Time ago
function timeAgo(ts) {
  if (!ts) return i18n.tr('time.never');
  const d = Math.max(0, Date.now() / 1000 - ts);
  if (d < 90) return i18n.tr('time.just_now');
  if (d < 3600) return i18n.tr('time.minutes_ago', { count: Math.round(d / 60) });
  if (d < 86400) return i18n.tr('time.hours_ago', { count: Math.round(d / 3600) });
  return i18n.tr('time.days_ago', { count: Math.round(d / 86400) });
}

// Swatch picker
function swatchPicker(initialColor, onPick) {
  const wrap = h('div', { class: 'swatches' });
  COLORS.forEach((_, i) => {
    const s = h('div', { class: 'swatch' + (i === initialColor ? ' sel' : ''), style: `background:${grad(i)}`, onclick: () => { wrap.querySelectorAll('.swatch').forEach((x) => x.classList.remove('sel')); s.classList.add('sel'); onPick(i); } });
    wrap.append(s);
  });
  return wrap;
}

// New instance modal
async function newInstanceModal() {
  let versions, def;
  try { ({ versions, default: def } = await api('/versions')); } catch (e) { toast(e.message, 'error'); return; }
  let forgeVers = null;
  try { forgeVers = new Set((await api('/forge/supported')).versions); } catch (_) { forgeVers = null; }
  const forgeOk = (v) => !forgeVers || !forgeVers.size || forgeVers.has(v);
  const fabricOk = (v) => { const p = String(v).split('.').map(Number); return p[0] > 1 || (p[0] === 1 && (p[1] || 0) >= 14); };
  let loader = fabricOk(def) ? 'fabric' : 'optifine';
  let color = Math.floor(Math.random() * 8);
  const name = h('input', { class: 'input', value: 'Yeni Instance', maxlength: 32 });
  const ver = h('select', { class: 'select' }, versions.map((v) => h('option', { value: v, selected: v === def }, v)));
  const segFabric = h('button', { class: 'sel', onclick: () => pick('fabric') }, 'Fabric (mod destekli)');
  const segOpti = h('button', { onclick: () => pick('optifine') }, 'OptiFine');
  const segVanilla = h('button', { onclick: () => pick('vanilla') }, 'Vanilla');
  const segForge = h('button', { onclick: () => pick('forge') }, 'Forge');
  function pick(l) { loader = l; segForge.classList.toggle('sel', l === 'forge'); segFabric.classList.toggle('sel', l === 'fabric'); segOpti.classList.toggle('sel', l === 'optifine'); segVanilla.classList.toggle('sel', l === 'vanilla'); }
  function syncLoader() { const ok = fabricOk(ver.value); segFabric.disabled = !ok; segFabric.title = ok ? '' : 'Fabric 1.14 ve üstü sürümlerde kullanılabilir'; segOpti.disabled = ok; segOpti.title = ok ? 'OptiFine seçeneği 1.14 öncesi sürümler içindir' : ''; segFabric.style.display = ok ? '' : 'none'; segOpti.style.display = ok ? 'none' : ''; const fOk = forgeOk(ver.value); segForge.disabled = !fOk; segForge.title = fOk ? 'Forge modları için' : 'Bu sürüm için Forge yok'; if (loader === 'forge' && fOk) pick('forge'); else if (loader === 'vanilla') pick('vanilla'); else pick(ok ? 'fabric' : 'optifine'); }
  ver.addEventListener('change', syncLoader);
  syncLoader();
  const body = h('div', { class: 'form', style: 'padding:0;gap:16px' }, h('label', {}, 'Ad', name), h('label', {}, 'Minecraft sürümü', ver), h('label', {}, 'Loader', h('div', { class: 'seg' }, segFabric, segOpti, segForge, segVanilla)), h('label', {}, 'Renk', swatchPicker(color, (i) => { color = i; })));
  openModal('Yeni instance', body, [{ label: 'Vazgeç', fn: (close) => close() }, { label: 'Oluştur', cls: 'primary', fn: async (close) => { try { const r = await api('/instances', { method: 'POST', body: { name: name.value, mc_version: ver.value, loader, color } }); close(); location.hash = '#/instance/' + r.instance.id; } catch (e) { toast(e.message, 'error'); } } }]);
}

// Local info modal
let instTab = 'mods';
async function localInfoModal(id, type, it) {
  const body = h('div', { class: 'muted' }, 'Yükleniyor…');
  openModal(it.title, body, [{ label: 'Kapat', fn: (close) => close() }]);
  try {
    const d = await api(`/instances/${id}/content/info?` + new URLSearchParams({ type, filename: it.filename }));
    const links = [['Web sitesi', d.homepage], ['Kaynak kodu', d.sources]].filter(([, u]) => u && /^https:\/\//i.test(u));
    const MB = (d.size / 1048576).toFixed(2);
    body.replaceChildren(h('div', { class: 'row', style: 'gap:14px;align-items:center;margin-bottom:14px' }, thumb(it), h('div', { class: 'row-main' }, h('div', { class: 'row-title' }, d.title), h('div', { class: 'row-sub', style: 'white-space:normal' }, [d.version, (d.authors || []).join(', '), `${MB} MB`].filter(Boolean).join(' • ')))), h('p', { style: 'margin:0 0 14px;line-height:1.55;white-space:pre-wrap' }, d.description || 'Bu dosya açıklama içermiyor ve Modrinth\'te eşleşen bir proje bulunamadı.'), links.length ? h('div', { style: 'display:flex;gap:8px;flex-wrap:wrap' }, links.map(([l, u]) => h('button', { class: 'btn small', onclick: () => openExternal(u) }, icon('link', 14), l))) : '', h('div', { class: 'row-sub', style: 'margin-top:12px;white-space:normal' }, d.filename));
  } catch (e) { body.textContent = e.message; }
}

// Thumb
function thumb(item) {
  if (item.icon) {
    const img = h('img', { class: 'thumb', src: item.icon, alt: '' });
    img.addEventListener('error', () => img.replaceWith(h('div', { class: 'thumb', style: `background:${grad(hashColor(item.title))}` }, initial(item.title))));
    return img;
  }
  return h('div', { class: 'thumb', style: `background:${grad(hashColor(item.title))}` }, initial(item.title));
}

// Page home
async function pageHome() {
  const instances = await loadInstances();
  const nodes = [h('header', { class: 'page-head' }, h('div', {}, h('h1', { id: 'home-greet' }, `Merhaba, ${S.account.name}`), h('p', { class: 'sub' }, 'Bugün hangi dünyaya dalıyoruz?')), h('button', { class: 'btn primary', onclick: newInstanceModal }, icon('plus', 18), 'Yeni instance'))];
  if (!instances.length) {
    nodes.push(h('div', { class: 'panel empty' }, h('div', { class: 'empty-orb' }, icon('plus', 34)), h('h3', {}, 'İlk instance\'ını oluştur'), h('p', { class: 'muted' }, 'Her instance\'ın kendi modları, dünyaları ve ayarları olur. İstediğin kadar kur.'), h('button', { class: 'btn primary', onclick: newInstanceModal }, icon('plus', 18), 'Instance oluştur')));
    return nodes;
  }
  const last = [...instances].sort((a, b) => (b.last_played || 0) - (a.last_played || 0))[0];
  nodes.push(h('div', { class: 'panel hero', style: cvars(last.color) }, art(last), h('div', { class: 'hero-info' }, h('div', { class: 'eyebrow' }, last.last_played ? 'SON OYNANAN' : 'BAŞLAMAYA HAZIR'), h('h3', {}, last.name), heroStats(last), h('div', { style: 'display:flex;gap:10px;flex-wrap:wrap;margin-top:20px' }, playButton(last, true), h('button', { class: 'btn big', onclick: () => { location.hash = '#/instance/' + last.id; } }, 'Aç')))));
  nodes.push(h('h2', {}, 'INSTANCE\'LARIN', h('span', { class: 'count' }, String(instances.length))));
  nodes.push(h('div', { class: 'grid' }, instances.map(tile), newTile()));
  return nodes;
}

// Page instance
async function pageInstance(id) {
  const cached = (CACHE.instances || []).find((i) => i.id === id);
  if (cached && !hasMods(cached) && instTab === 'mods') instTab = 'resourcepacks';
  const listUrl = () => (instTab === 'worlds' ? `/instances/${id}/worlds` : instTab === 'servers' ? `/instances/${id}/servers` : `/instances/${id}/content?type=${instTab}`);
  const [instances, first] = await Promise.all([loadInstances(), api(listUrl())]);
  const inst = instances.find((i) => i.id === id);
  if (!inst) { location.hash = '#/home'; return []; }
  let data = first;
  if (!hasMods(inst) && instTab === 'mods') { instTab = 'resourcepacks'; data = await api(listUrl()); }
  const isWorld = instTab === 'worlds';
  const isServer = instTab === 'servers';
  const items = data.items || [];
  if (isServer && !items.some((server) => server.address?.toLowerCase() === 'lunexvanilla.com')) {
    items.push({ name: 'Lunex Vanilla', address: 'lunexvanilla.com', source_index: -1, unsaved: true });
  }
  if (data.identifying && !isWorld && !isServer) {
    const hash0 = location.hash, sig0 = JSON.stringify(items);
    let tries = 0;
    const again = async () => {
      if (location.hash !== hash0 || ++tries > 4) return;
      try {
        const r = await api(listUrl() + '&poll=1');
        if (location.hash !== hash0) return;
        if (JSON.stringify(r.items) !== sig0) { route(); return; }
        if (r.identifying) setTimeout(again, 2500);
      } catch (_) {}
    };
    setTimeout(again, 2500);
  }
  const tabs = Object.entries(TYPES).filter(([k]) => !(k === 'mods' && !hasMods(inst))).map(([k, t]) => h('button', { class: 'tab' + (k === instTab ? ' active' : ''), onclick: () => { instTab = k; route(); } }, t.label, h('span', { class: 'tab-n' }, String(inst.counts[k] || 0)))).concat(h('button', { class: 'tab' + (isServer ? ' active' : ''), onclick: () => { instTab = 'servers'; route(); } }, 'Sunucular', h('span', { class: 'tab-n' }, String(inst.counts.servers || 0))));
  const fmtSize = (b) => (b >= 1073741824 ? (b / 1073741824).toFixed(2) + ' GB' : (b / 1048576).toFixed(1) + ' MB');
  const worldRows = isWorld ? items.map((w) => h('div', { class: 'panel row world-row' }, h('div', { class: w.source ? 'clickable' : '', onclick: () => { if (w.source) location.hash = projectHref(w.source, w.project_id, id, 'world'); } }, w.icon ? h('img', { class: 'thumb world-thumb', src: w.icon, alt: '' }) : h('div', { class: 'thumb world-thumb', style: `background:${grad(hashColor(w.title))}` }, icon('globe', 22))), h('div', { class: 'row-main' }, h('div', { class: 'row-title' }, w.title), h('div', { class: 'row-sub' }, [fmtSize(w.size), 'Son oynanma: ' + (w.modified ? new Date(w.modified * 1000).toLocaleDateString('tr-TR') : '-'), w.folder !== w.title ? w.folder : ''].filter(Boolean).join(' • '))), w.source ? h('span', { class: 'chip tiny green' }, 'CurseForge') : h('span', { class: 'chip tiny' }, 'Yerel'), h('button', { class: 'icon-btn', title: 'Sil', onclick: async () => { if (!(await confirmDialog(`"${w.title}" dünyası kalıcı olarak silinsin mi? Bu geri alınamaz.`, 'Sil'))) return; try { await api(`/instances/${id}/worlds/delete`, { method: 'POST', body: { folder: w.folder } }); await loadInstances(); route(); } catch (e) { toast(e.message, 'error'); } } }, icon('trash', 17)))) : [];
  const serverRows = isServer ? items.map((server) => h('div', { class: 'panel row server-row' }, h('div', { class: 'thumb server-thumb' }, server.icon ? h('img', { class: 'server-ico', src: server.icon, alt: '' }) : icon('globe', 21)), h('div', { class: 'row-main' }, h('div', { class: 'row-title' }, server.name), h('div', { class: 'row-sub server-address' }, server.address)), server.unsaved ? h('button', { class: 'btn small', onclick: async () => { try { await api(`/instances/${id}/servers/add`, { method: 'POST', body: { name: server.name, address: server.address } }); toast('Sunucu Minecraft listene eklendi'); route(); } catch (e) { toast(e.message, 'error'); } } }, icon('plus', 14), 'Oyuna ekle') : h('button', { class: 'btn small', onclick: () => copyServerAddress(server.address) }, icon('copy', 14), 'Adresi kopyala'), server.unsaved ? null : h('button', { class: 'btn small', title: 'Sunucuya doğrudan bağlan', onclick: () => connectServer(id, server.address) }, icon('play', 14, true), 'Katıl'), server.unsaved ? null : h('button', { class: 'icon-btn', title: 'Sunucuyu listeden sil', onclick: async () => { if (!(await confirmDialog(`"${server.name}" Minecraft sunucu listesinden silinsin mi?`, 'Sil'))) return; try { await api(`/instances/${id}/servers/delete`, { method: 'POST', body: { index: server.source_index } }); toast('Sunucu listeden silindi'); route(); } catch (e) { toast(e.message, 'error'); } } }, icon('trash', 17)))) : [];
  const rows = isWorld || isServer ? [] : items.map((it) => {
    const href = indexedProjectHref(it.project_id, id, TYPES[instTab].ptype);
    const go = href ? () => { location.hash = href; } : () => localInfoModal(id, instTab, it);
    return h('div', { class: 'panel row' + (it.enabled ? '' : ' off') }, h('div', { class: 'clickable', onclick: go, title: 'Detayları aç' }, thumb(it)), h('div', { class: 'row-main clickable', onclick: go, title: href ? 'Açıklama, bağlantı ve sürüm değiştirme' : 'Dosya bilgileri' }, h('div', { class: 'row-title' }, it.title), h('div', { class: 'row-sub' }, it.version ? `${it.version} • ${it.filename}` : it.filename)), h('button', { class: 'btn small', title: href ? 'Açıklama, web sitesi bağlantısı ve sürüm değiştirme' : 'Dosya bilgileri', onclick: go }, icon('compass', 14), href ? 'Detay / Sürüm' : 'Detay'), h('button', { class: 'toggle' + (it.enabled ? ' on' : ''), title: it.enabled ? 'Kapat' : 'Aç', onclick: async () => { try { await api(`/instances/${id}/content/toggle`, { method: 'POST', body: { type: instTab, filename: it.filename } }); route(); } catch (e) { toast(e.message, 'error'); } } }), h('button', { class: 'icon-btn', title: 'Sil', onclick: async () => { if (!(await confirmDialog(`"${it.title}" silinsin mi?`, 'Sil'))) return; try { await api(`/instances/${id}/content/delete`, { method: 'POST', body: { type: instTab, filename: it.filename } }); route(); } catch (e) { toast(e.message, 'error'); } } }, icon('trash', 17)));
  });
  return [h('button', { class: 'btn small', style: 'margin-bottom:16px', onclick: () => { location.hash = '#/home'; } }, icon('back', 15), 'Geri'), h('div', { class: 'panel hero', style: cvars(inst.color) }, art(inst), h('div', { class: 'hero-info' }, h('div', { class: 'eyebrow' }, 'INSTANCE'), h('h3', {}, inst.name), heroStats(inst), h('div', { style: 'display:flex;gap:10px;flex-wrap:wrap;margin-top:20px' }, playButton(inst, true), h('button', { class: 'btn big', onclick: () => api(`/instances/${id}/folder`, { method: 'POST' }).catch((e) => toast(e.message, 'error')) }, icon('folder', 18), 'Klasör'), h('button', { class: 'btn big', onclick: () => settingsModal(inst) }, icon('gear', 18), 'Ayarlar')))), h('div', { class: 'tabs' }, tabs), h('div', { style: 'display:flex;justify-content:flex-end;gap:8px;margin-bottom:12px' }, isServer ? h('button', { class: 'btn small', onclick: () => addServerModal(id) }, icon('plus', 15), 'Sunucu ekle') : null, isWorld ? h('button', { class: 'btn small', onclick: () => api(`/instances/${id}/worlds/folder`, { method: 'POST' }).catch((e) => toast(e.message, 'error')) }, icon('folder', 15), 'Saves klasörü') : null, !isServer ? h('button', { class: 'btn primary small', onclick: () => { location.hash = `#/browse?instance=${id}&type=${TYPES[instTab].ptype}` + (isWorld ? '&source=curseforge' : ''); } }, icon('compass', 15), isWorld ? 'Hazır dünya indir' : 'Keşfet\'ten ekle') : null), isServer ? h('div', { class: 'server-manager' }, items.length ? h('div', { class: 'list' }, serverRows) : h('div', { class: 'panel empty' }, h('h3', {}, 'Henüz kayıtlı sunucu yok'), h('p', { class: 'muted' }, 'Oyuna eklediğin sunucular burada görünür.'))) : items.length ? h('div', { class: 'list' }, isWorld ? worldRows : rows) : h('div', { class: 'panel empty' }, isWorld ? [h('div', { class: 'empty-orb' }, icon('globe', 34)), h('h3', {}, 'Henüz dünya yok'), h('p', { class: 'muted' }, 'CurseForge\'dan hazır macera, parkur ve şehir haritalarını tek tıkla indirebilirsin.')] : h('p', { class: 'muted' }, 'Burada henüz bir şey yok. Modrinth veya CurseForge\'dan ekleyebilirsin.'))];
}

// Settings modal
function settingsModal(inst) {
  let color = inst.color;
  let iconKey = null;
  const name = h('input', { class: 'input', value: inst.name, maxlength: 32 });
  const ramLabel = h('span', {}, `${(inst.ram / 1024).toFixed(1)} GB`);
  const ram = h('input', { type: 'range', min: 1024, max: 16384, step: 512, value: inst.ram, oninput: () => { ramLabel.textContent = `${(ram.value / 1024).toFixed(1)} GB`; } });
  const body = h('div', { class: 'form', style: 'padding:0;gap:16px' }, h('label', {}, 'Ad', name), h('label', {}, h('span', {}, 'RAM: ', ramLabel), ram), h('label', {}, 'İkon', iconPicker(inst, (key) => { iconKey = key; })), h('label', {}, 'Renk', swatchPicker(color, (i) => { color = i; })), h('div', { style: 'display:flex;gap:10px;flex-wrap:wrap' }, h('button', { class: 'btn small', onclick: () => { launch(inst.id, true); } }, 'Dosyaları onar ve başlat'), h('button', { class: 'btn small danger', onclick: async () => { if (!(await confirmDialog(`"${inst.name}" ve içindeki tüm dünyalar/modlar kalıcı olarak silinecek.`, 'Sil'))) return; try { await api(`/instances/${inst.id}/delete`, { method: 'POST' }); closeAll(); location.hash = '#/home'; } catch (e) { toast(e.message, 'error'); } } }, 'Instance\'ı sil')));
  let closeAll = () => {};
  closeAll = openModal('Instance ayarları', body, [{ label: 'Vazgeç', fn: (close) => close() }, { label: 'Kaydet', cls: 'primary', fn: async (close) => { try { const payload = { name: name.value, ram: Number(ram.value), color }; if (iconKey) payload.icon_key = iconKey; await api(`/instances/${inst.id}/update`, { method: 'POST', body: payload }); close(); route(); } catch (e) { toast(e.message, 'error'); } } }]);
}

// Icon picker
function iconPicker(inst, onPickBuiltin) {
  let liveInst = { ...inst };
  const preview = h('div', { class: 'icon-preview' + (liveInst.custom_icon ? ' has-img' : ''), style: `background:${grad(inst.color)}` }, instanceGlyph(liveInst, 64));
  const refreshPreview = () => { preview.classList.toggle('has-img', !!liveInst.custom_icon); preview.replaceChildren(instanceGlyph(liveInst, 64)); };
  function choiceGlyph(key) { const s = icon('bolt', 20, true); s.innerHTML = INSTANCE_ICONS[key]; return s; }
  const grid = h('div', { class: 'icon-grid' }, ICON_KEYS.map((key) => h('button', { class: 'icon-choice' + (key === inst.icon_key && !inst.custom_icon ? ' sel' : ''), title: key, onclick: (e) => { grid.querySelectorAll('.icon-choice').forEach((b) => b.classList.remove('sel')); e.currentTarget.classList.add('sel'); liveInst = { ...liveInst, icon_key: key, custom_icon: false }; refreshPreview(); onPickBuiltin(key); } }, choiceGlyph(key))));
  const fileInput = h('input', { type: 'file', accept: 'image/*', style: 'display:none' });
  const uploadBtn = h('button', { class: 'btn small', onclick: () => fileInput.click() }, 'Resim yükle');
  const resetBtn = h('button', { class: 'btn small', style: inst.custom_icon ? '' : 'display:none', onclick: async () => { try { const r = await api(`/instances/${inst.id}/icon/reset`, { method: 'POST' }); liveInst = r.instance; refreshPreview(); resetBtn.style.display = 'none'; toast('Yüklenen resim kaldırıldı'); } catch (e) { toast(e.message, 'error'); } } }, 'Yüklenen resmi kaldır');
  fileInput.addEventListener('change', async () => { const file = fileInput.files[0]; if (!file) return; try { const dataUrl = await resizeImageFile(file); const r = await api(`/instances/${inst.id}/icon`, { method: 'POST', body: { data_url: dataUrl } }); liveInst = r.instance; refreshPreview(); resetBtn.style.display = ''; toast('İkon güncellendi'); } catch (e) { toast(e.message, 'error'); } });
  return h('div', { style: 'display:flex;flex-direction:column;gap:12px' }, h('div', { style: 'display:flex;gap:14px;align-items:center' }, preview, h('div', { style: 'display:flex;gap:8px;flex-wrap:wrap' }, uploadBtn, resetBtn, fileInput)), grid);
}

// Resize image
function resizeImageFile(file, size = 256) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('Dosya okunamadı'));
    reader.onload = () => { const img = new Image(); img.onerror = () => reject(new Error('Resim açılamadı')); img.onload = () => { const canvas = document.createElement('canvas'); canvas.width = size; canvas.height = size; const ctx = canvas.getContext('2d'); const s = Math.min(img.width, img.height); ctx.drawImage(img, (img.width - s) / 2, (img.height - s) / 2, s, s, 0, 0, size, size); resolve(canvas.toDataURL('image/png')); }; img.src = reader.result; };
    reader.readAsDataURL(file);
  });
}

// Page console
function pageConsole() {
  consoleEl = h('div', { class: 'console', id: 'console' });
  logLines.forEach(l => consoleEl.append(document.createTextNode(l + '\n')));
  consoleEl.scrollTop = consoleEl.scrollHeight;
  return [h('button', { class: 'btn small', style: 'margin-bottom:16px', onclick: () => { location.hash = '#/home'; } }, icon('back', 15), 'Geri'), h('div', { class: 'panel', style: 'padding:0' }, consoleEl)];
}

// Page account
async function pageAccount() {
  const account = await api('/account');
  const hasSession = account.has_session;
  const name = account.name || 'Oyuncu';
  const mode = account.mode || 'offline';
  return [h('button', { class: 'btn small', style: 'margin-bottom:16px', onclick: () => { location.hash = '#/home'; } }, icon('back', 15), 'Geri'), h('div', { class: 'panel hero', style: 'background:linear-gradient(135deg,var(--c1),var(--c2))' }, h('div', { class: 'hero-info' }, h('div', { class: 'eyebrow' }, 'HESAP'), h('h3', {}, name), h('div', { class: 'stats' }, stat('Mod', capitalize(mode)))), h('div', { class: 'panel' }, h('h3', {}, 'Hesap Yönetimi'), h('p', { class: 'muted', style: 'margin-bottom:16px' }, hasSession ? 'Microsoft hesabınızla oturum açmışsınız. Skin, cape ve Realm erişiminiz var.' : 'Çevrimdışı moddasınız. Microsoft hesabı ekleyerek skin, cape ve Realm özelliklerini açabilirsiniz.'), h('div', { style: 'display:flex;gap:8px;flex-wrap:wrap' }, hasSession ? h('button', { class: 'btn', onclick: async () => { try { await api('/account/logout', { method: 'POST' }); toast('Çıkış yapıldı'); route(); } catch (e) { toast(e.message, 'error'); } } }, 'Çıkış Yap') : h('button', { class: 'btn primary', onclick: () => { location.hash = '#/account?action=add_microsoft'; } }, icon('plus', 15), 'Microsoft Hesabı Ekle'), h('button', { class: 'btn', onclick: () => { location.hash = '#/account?action=add_offline'; } }, icon('plus', 15), 'Çevrimdışı Hesap Ekle')))), h('div', { class: 'panel' }, h('h3', {}, 'Discord Rich Presence'), h('p', { class: 'muted', style: 'margin-bottom:16px' }, 'Oyun durumunuzu Discord\'ta paylaşın.'), h('button', { class: 'btn', onclick: () => { location.hash = '#/account?discord=1'; } }, 'Discord Ayarları'))];
}

// Page settings
function pageSettings() {
  return [h('button', { class: 'btn small', style: 'margin-bottom:16px', onclick: () => { location.hash = '#/home'; } }, icon('back', 15), 'Geri'), h('div', { class: 'panel' }, h('h3', {}, 'Ayarlar'), h('p', { class: 'muted', style: 'margin-bottom:16px' }, 'Tüm ayarlar yerel olarak saklanır. Ayarlar menüsü yakında eklenecek.'), h('button', { class: 'btn primary', onclick: () => { startActivity('com.riven.amethyst.SettingsActivity'); } }, icon('gear', 15), 'Ayarları Aç'))];
}

// Start Android activity
function startActivity(className) {
  if (isAndroid) {
    RivenAndroid.openUrl('riven://settings');
  }
}

// Page browse
const SOURCES = { modrinth: 'Modrinth', curseforge: 'CurseForge' };
const BTYPES = [['mod', 'Modlar'], ['modpack', 'Modpack\'ler'], ['resourcepack', 'Resource Pack'], ['shader', 'Shader'], ['world', 'Dünyalar']];
const SORTS = [['relevance', 'İlgili'], ['downloads', 'En çok indirilen'], ['updated', 'Son güncellenen'], ['newest', 'En yeni']];

async function pageBrowse(q) {
  B.source = q.source || 'modrinth';
  B.q = q.q || '';
  B.type = q.type || 'mod';
  B.instance = q.instance || null;
  B.sort = q.sort || 'relevance';
  B.mc = q.mc || '';
  B.offset = 0;
  B.hits = [];
  B.total = 0;
  B.seq++;
  const mySeq = B.seq;
  const isCurseForge = B.source === 'curseforge';
  const cfConfigured = await api('/curseforge/status').then(r => r.configured).catch(() => false);
  const cfBaked = B.cf.baked;
  const showCfSetup = isCurseForge && !cfConfigured && !cfBaked;

  const tabs = [['modrinth', 'Modrinth'], ['curseforge', 'CurseForge']].map(([src, label]) => h('button', { class: 'tab' + (src === B.source ? ' active' : ''), onclick: () => { B.source = src; B.offset = 0; B.seq++; route(); } }, label));
  const typeTabs = BTYPES.map(([t, label]) => h('button', { class: 'tab' + (t === B.type ? ' active' : ''), onclick: () => { B.type = t; B.offset = 0; B.seq++; route(); } }, label));
  const sortSelect = h('select', { class: 'select', onchange: () => { B.sort = sortSelect.value; B.offset = 0; B.seq++; route(); } }, SORTS.map(([v, l]) => h('option', { value: v, selected: v === B.sort }, l)));

  const searchInput = h('input', { class: 'input', placeholder: 'Ara...', value: B.q, oninput: Utils.debounce(() => { B.q = searchInput.value.trim(); B.offset = 0; B.seq++; route(); }, 300) });

  const results = h('div', { class: 'list' });
  const loadMoreBtn = h('button', { class: 'btn', style: 'width:100%', onclick: () => { B.offset += 20; B.seq++; loadResults(); } }, 'Daha fazla yükle');

  async function loadResults() {
    if (mySeq !== B.seq) return;
    results.textContent = 'Yükleniyor...';
    try {
      const res = await api(`/${B.source}/search`, { method: 'GET' });
      B.hits = res.hits || [];
      B.total = res.total || 0;
      renderResults();
    } catch (e) {
      results.textContent = e.message;
    }
  }

  function renderResults() {
    if (mySeq !== B.seq) return;
    results.replaceChildren(...B.hits.map(renderHit), B.offset + B.hits.length < B.total ? loadMoreBtn : null);
  }

  function renderHit(hit) {
    return h('div', { class: 'card' }, h('div', { class: 'card-top' }, h('div', { class: 'thumb', style: `background:${grad(hashColor(hit.title))}` }, initial(hit.title)), h('div', { class: 'row-main' }, h('div', { class: 'row-title' }, hit.title), h('div', { class: 'row-sub' }, [hit.version, hit.author, `${hit.downloads} indirme`].filter(Boolean).join(' • ')))), h('button', { class: 'btn small', onclick: () => { location.hash = projectHref(B.source, hit.project_id, B.instance, B.type); } }, 'Detay'));
  }

  loadResults();

  const cfSetup = showCfSetup ? cfSetupPanel() : null;

  return [h('button', { class: 'btn small', style: 'margin-bottom:16px', onclick: () => { location.hash = '#/home'; } }, icon('back', 15), 'Geri'), h('div', { class: 'panel' }, h('div', { style: 'display:flex;gap:8px;flex-wrap:wrap;margin-bottom:16px' }, searchInput, h('div', { class: 'tabs' }, tabs), sortSelect)), h('div', { class: 'tabs' }, typeTabs), cfSetup, results];
}

// Project page
function projectHref(source, projectId, instance, type) {
  return `#/project/${source}/${projectId}?instance=${instance || ''}&type=${type}`;
}

function indexedProjectHref(projectId, instance, type) {
  return `#/project/modrinth/${projectId}?instance=${instance}&type=${type}`;
}

async function pageProject(arg, q) {
  const [source, projectId] = arg.split('/');
  if (!source || !projectId) { location.hash = '#/browse'; return []; }
  const instance = q.instance || null;
  const type = q.type || 'mod';
  const mySeq = ++B.seq;
  const info = await api(`/project/info`, { method: 'GET', body: { source, project_id: projectId, type, instance } }).catch(e => { toast(e.message, 'error'); return null; });
  if (!info) return [];
  if (mySeq !== B.seq) return [];
  const versions = info.versions || [];
  const versionRows = versions.map(v => h('div', { class: 'panel row' }, h('div', { class: 'row-main' }, h('div', { class: 'row-title' }, v.version), h('div', { class: 'row-sub' }, [v.loader, v.date].filter(Boolean).join(' • '))), h('button', { class: 'btn small', onclick: async () => { try { await api('/project/version', { method: 'POST', body: { source, project_id: projectId, type, version_id: v.id, instance } }); toast('Sürüm kuruldu'); route(); } catch (e) { toast(e.message, 'error'); } } }, 'Kur')));
  return [h('button', { class: 'btn small', style: 'margin-bottom:16px', onclick: () => { location.hash = '#/browse'; } }, icon('back', 15), 'Geri'), h('div', { class: 'panel hero', style: 'background:linear-gradient(135deg,var(--c1),var(--c2))' }, h('div', { class: 'hero-info' }, h('h3', {}, info.title), h('p', { class: 'muted' }, info.description || '')), h('div', { class: 'list' }, versionRows)];
}

// Welcome screen
async function welcomeScreen() {
  // Check if first run
  const seen = localStorage.getItem('riven_welcome_seen');
  if (seen) return;
  localStorage.setItem('riven_welcome_seen', 'true');
  
  const close = openModal('Riven Launcher\'a Hoş Geldiniz', h('div', { style: 'text-align:center' }, h('p', { class: 'muted' }, 'Modern, hızlı ve özelleştirilebilir Minecraft launcher.'), h('div', { class: 'swatches', style: 'justify-content:center;margin:16px 0' }, COLORS.map((_, i) => h('div', { class: 'swatch' + (i === 0 ? ' sel' : ''), style: `background:${grad(i)}`, onclick: (e) => { document.querySelectorAll('.swatch').forEach(x => x.classList.remove('sel')); e.target.classList.add('sel'); applyTheme(Object.keys(THEMES)[i] || 'aqua'); } }))), [{ label: 'Başla', cls: 'primary', fn: (c) => { c(); applyTheme('aqua'); } }]);
}

// Initialize
document.addEventListener('DOMContentLoaded', async () => {
  // Apply saved theme
  const savedTheme = localStorage.getItem('riven_theme') || 'aqua';
  const savedAccent = localStorage.getItem('riven_accent') || '';
  applyTheme(savedTheme, savedAccent);
  
  // Build statusbar
  buildStatusbar();
  
  // Show welcome if first run
  await welcomeScreen();
  
  // Initial render
  await pollOnce();
  schedulePoll();
  
  // Handle hash changes
  window.addEventListener('hashchange', route);
  
  // Initial route
  if (!location.hash) location.hash = '#/home';
  else await route();
  
  // Handle Android back button
  if (isAndroid) {
    document.addEventListener('backbutton', () => {
      if (location.hash !== '#/home') {
        location.hash = '#/home';
      } else {
        RivenAndroid.minimizeApp();
      }
    }, false);
  }
});

// Handle auth callback from native
window.addEventListener('riven-auth-callback', (e) => {
  // Handle Microsoft auth callback
  const data = e.detail;
  if (data.code) {
    // Process auth code
    api('/account/browser-start', { method: 'POST', body: data }).then(() => {
      toast('Giriş başarılı!');
      route();
    }).catch(err => toast(err.message, 'error'));
  }
});

// Export for Android bridge
window.RivenApp = {
  launchInstance: (id, repair, server) => launch(id, repair, server),
  openFolder: (path) => api(`/instances/${path}/folder`, { method: 'POST' }),
  openUrl: (url) => openExternal(url),
  getAccountInfo: () => api('/account'),
  minimize: () => isAndroid && RivenAndroid.minimizeApp(),
  close: () => isAndroid && RivenAndroid.closeApp(),
  toast: (msg, type) => toast(msg, type)
};