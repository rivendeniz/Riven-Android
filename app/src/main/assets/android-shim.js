/* Riven Launcher — Android arayüz katmanı.
   Masaüstündeki C# sunucusunun yerine geçer: /api/... isteklerini cihazda (localStorage) karşılar.
   Oyun başlatma / kurulum gibi masaüstüne özel işler yoktur; arayüz bunlar için "mobil" kipine geçer. */
(function () {
  'use strict';
  var VERSION = '2.4.2';
  var KEY = 'riven.android.v1';
  var ICONS = ['diamond', 'star', 'heart', 'sword', 'shield', 'skull', 'potion', 'chest', 'bolt', 'compass', 'pickaxe', 'anvil'];
  var PRESETS = [['turkuaz', 'Turkuaz', '#22d3ee'], ['zumrut', 'Zümrüt', '#22c55e'], ['okyanus', 'Okyanus', '#38bdf8'],
    ['ametist', 'Ametist', '#a855f7'], ['gul', 'Gül', '#fb7185'], ['kehribar', 'Kehribar', '#f59e0b'], ['kizil', 'Kızıl', '#ef4444']];
  var VERSIONS = ['1.21.11', '1.21.10', '1.21.8', '1.21.5', '1.21.4', '1.21.1', '1.20.6', '1.20.4', '1.20.1',
    '1.19.4', '1.18.2', '1.17.1', '1.16.5', '1.12.2', '1.8.9'];
  var FORGE = ['1.20.1', '1.19.4', '1.18.2', '1.16.5', '1.12.2', '1.8.9'];
  var MR = 'https://api.modrinth.com/v2';
  var NOT_ON_ANDROID = 'Bu özellik Android sürümünde yok (yalnızca arayüz).';

  /* ------------------------------------------------------------ kalıcı veri */
  var mem = null;
  function defaults() {
    return { theme: 'aqua', accent: '', lang: 'tr', ny_cfg: '', riven_theme: 'auto', ui_accent: '#22d3ee', ui_glass: 62, ui_hud: true,
      offline_name: '', instances: [], friends: [], skins: [], skin_active: null, discord: { enabled: true, show_name: true } };
  }
  function load() {
    if (mem) return mem;
    var d = defaults();
    try {
      var raw = window.localStorage.getItem(KEY);
      if (raw) { var o = JSON.parse(raw); if (o && typeof o === 'object') for (var k in o) d[k] = o[k]; }
    } catch (_) { /* depolama yoksa bellekte devam */ }
    mem = d; return mem;
  }
  function save() { try { window.localStorage.setItem(KEY, JSON.stringify(mem)); } catch (_) { /* yoksay */ } }
  function ApiError(msg, code) { this.message = msg; this.code = code || 400; }
  function fail(msg, code) { throw new ApiError(msg, code); }
  function str(v, d) { return typeof v === 'string' ? v : (d === undefined ? '' : d); }
  function rid() { var s = ''; while (s.length < 10) s += Math.floor(Math.random() * 16).toString(16); return s; }
  function hex32(name) {   // yalnızca arayüz için kararlı sahte UUID
    var h = 2166136261, out = '';
    for (var r = 0; r < 4; r++) {
      for (var i = 0; i < name.length; i++) { h ^= name.charCodeAt(i) + r; h = Math.imul(h, 16777619) >>> 0; }
      out += ('00000000' + (h >>> 0).toString(16)).slice(-8);
    }
    return out.slice(0, 8) + '-' + out.slice(8, 12) + '-' + out.slice(12, 16) + '-' + out.slice(16, 20) + '-' + out.slice(20, 32);
  }

  /* ------------------------------------------------------------ yanıt şekilleri */
  function accountInfo() {
    var c = load(), name = str(c.offline_name).trim();
    return { has_session: false, name_set: name !== '', imported: false, mode: 'offline', name: name || 'Player', offline_name: name || 'Player',
      client_id: '', client_id_baked: true, keyring: false, curseforge: false };
  }
  function pub(inst) {
    var o = JSON.parse(JSON.stringify(inst));
    if (!o.icon_key) o.icon_key = ICONS[0];
    o.custom_icon = false; o.icon_rev = o.icon_rev || 0;
    o.counts = { mods: 0, resourcepacks: 0, shaders: 0, worlds: 0, servers: 0 };
    return o;
  }
  function getInst(id) {
    var l = load().instances;
    for (var i = 0; i < l.length; i++) if (l[i].id === id) return l[i];
    return fail('Instance bulunamadı.', 404);
  }
  function stateObj(q) {
    var c = load();
    return { status: 'Hazır', progress: 0, preparing: false, running: [], account: accountInfo(), logs: [], log_idx: parseInt(q.since || '0', 10) || 0,
      theme: c.theme, accent: c.accent, lang: c.lang, ny_cfg: c.ny_cfg, game_theme: c.riven_theme,
      ui_accent: c.ui_accent, ui_glass: c.ui_glass, ui_hud: c.ui_hud, ui_presets: PRESETS,
      update: { state: 'idle', version: '', progress: 0, message: '' }, app_version: VERSION, mobile: true, crash: null };
  }
  function skinsPublic() {
    var c = load(), items = c.skins.map(function (s) { return { id: s.id, name: s.name, slim: !!s.slim }; });
    var act = items.some(function (s) { return s.id === c.skin_active; }) ? c.skin_active : null;
    return { items: items, active: act };
  }
  function friendsList() { return load().friends.slice(); }

  /* ------------------------------------------------------------ Modrinth (doğrudan tarayıcıdan) */
  function mrJson(url) {
    return window.__rawFetch(url).then(function (r) {
      if (!r.ok) throw new ApiError('Modrinth hata verdi (' + r.status + ').', 502);
      return r.json();
    }, function () { throw new ApiError("Modrinth'e ulaşılamadı. İnternet bağlantını kontrol et.", 502); });
  }
  function mrSearch(q) {
    var ptype = q.type || 'mod';
    if (['mod', 'resourcepack', 'shader', 'modpack'].indexOf(ptype) < 0) return Promise.resolve({ hits: [], total: 0, offset: 0 });
    var facets = [['project_type:' + ptype]], inst = null;
    if (q.instance) { try { inst = getInst(q.instance); } catch (_) { inst = null; } }
    if (ptype === 'modpack') { facets.push(['categories:fabric']); if (q.mc) facets.push(['versions:' + q.mc]); }
    else if (inst) { facets.push(['versions:' + inst.mc_version]); if (ptype === 'mod') facets.push(['categories:' + (inst.loader === 'forge' ? 'forge' : 'fabric')]); }
    var sort = ['relevance', 'downloads', 'updated', 'newest'].indexOf(q.sort) >= 0 ? q.sort : 'relevance';
    var query = (q.q || '').trim(); if (sort === 'relevance' && query === '') sort = 'downloads';
    var off = Math.max(0, parseInt(q.offset || '0', 10) || 0);
    var url = MR + '/search?query=' + encodeURIComponent(query) + '&facets=' + encodeURIComponent(JSON.stringify(facets)) + '&limit=20&offset=' + off + '&index=' + sort;
    return mrJson(url).then(function (d) {
      var hits = (d.hits || []).map(function (h) {
        var slug = str(h.slug);
        return { project_id: h.project_id, title: str(h.title), author: str(h.author), description: str(h.description), icon: h.icon_url || null,
          downloads: Number(h.downloads) || 0, installed: false, url: /^[\w\-]{1,80}$/.test(slug) ? 'https://modrinth.com/' + ptype + '/' + slug : null,
          categories: (h.display_categories || []).slice(0, 3) };
      });
      return { hits: hits, total: Math.max(0, Number(d.total_hits) || 0), offset: off };
    });
  }
  function mrInfo(q) {
    var pid = q.project_id || q.id || '', ptype = q.type || 'mod';
    if (!pid) fail('Proje kimliği yok.');
    return Promise.all([mrJson(MR + '/project/' + encodeURIComponent(pid)), mrJson(MR + '/project/' + encodeURIComponent(pid) + '/members').catch(function () { return []; })])
      .then(function (res) {
        var p = res[0] || {}, team = res[1] || [], owner = '';
        for (var i = 0; i < team.length; i++) if (team[i] && team[i].role === 'Owner' && team[i].user) owner = str(team[i].user.username);
        var gallery = (p.gallery || []).map(function (g) { return g && g.url; }).filter(function (u) { return typeof u === 'string' && u.indexOf('https://') === 0; });
        return { type: ptype, title: str(p.title), author: owner, description: str(p.description), summary: str(p.description), body: str(p.body),
          body_format: 'markdown', downloads: Number(p.downloads) || 0, followers: Number(p.followers) || 0, icon: p.icon_url || null,
          url: 'https://modrinth.com/' + ptype + '/' + str(p.slug), categories: p.categories || [], versions: [], gallery: gallery, installed: null };
      });
  }

  /* ------------------------------------------------------------ yönlendirme tablosu */
  var R = [];
  function r(method, re, fn) { R.push([method, new RegExp('^' + re + '$'), fn]); }
  var OK = function () { return { ok: true }; };
  var NA = function () { fail(NOT_ON_ANDROID); };
  var ID = '/instances/([a-f0-9]{10})';

  r('GET', '/state', function (m, q) { return stateObj(q); });
  r('POST', '/bye', OK);
  r('GET', '/win/info', function () { return { native: false, os: 'android' }; });
  r('POST', '/win/(minimize|maximize|close|bounds)', OK);
  r('GET', '/win/bounds', function () { return { x: 0, y: 0, w: 0, h: 0, max: false }; });
  r('POST', '/update/check', OK);
  r('POST', '/update/install', function () { fail('Kurulacak bir güncelleme hazır değil.'); });
  r('GET', '/versions', function () { return { versions: VERSIONS, 'default': VERSIONS[0] }; });
  r('GET', '/forge/supported', function () { return { versions: FORGE }; });

  r('GET', '/instances', function () { return { instances: load().instances.map(pub) }; });
  r('POST', '/instances', function (m, q, b) {
    var name = str(b.name).trim(); if (!name) fail('Ad boş olamaz.'); if (name.length > 32) name = name.slice(0, 32);
    var mc = str(b.mc_version, VERSIONS[0]); if (!/^[0-9A-Za-z._\-]{1,32}$/.test(mc)) fail('Geçersiz sürüm.');
    var loader = str(b.loader, 'fabric');
    if (['fabric', 'forge', 'optifine', 'vanilla'].indexOf(loader) < 0) fail('Geçersiz loader.');
    if (loader === 'forge' && FORGE.indexOf(mc) < 0) fail(mc + ' için Forge sürümü bulunamadı.');
    var col = parseInt(b.color, 10) || 0;
    var inst = { id: rid(), name: name, mc_version: mc, loader: loader, ram: 4096, color: ((col % 8) + 8) % 8, created: Date.now() / 1000, last_played: 0,
      icon_key: ICONS.indexOf(b.icon_key) >= 0 ? b.icon_key : ICONS[Math.floor(Math.random() * ICONS.length)], custom_icon: false, icon_rev: 0 };
    load().instances.push(inst); save(); return { instance: pub(inst) };
  });
  r('POST', ID + '/update', function (m, q, b) {
    var i = getInst(m[1]);
    if (typeof b.name === 'string' && b.name.trim()) i.name = b.name.trim().slice(0, 32);
    if (b.ram != null && isFinite(b.ram)) i.ram = Math.max(512, Math.min(65536, parseInt(b.ram, 10)));
    if (b.color != null && isFinite(b.color)) i.color = ((parseInt(b.color, 10) % 8) + 8) % 8;
    if (typeof b.icon_key === 'string' && ICONS.indexOf(b.icon_key) >= 0) i.icon_key = b.icon_key;
    if (typeof b.mc_version === 'string' && /^[0-9A-Za-z._\-]{1,32}$/.test(b.mc_version)) i.mc_version = b.mc_version;
    if (typeof b.loader === 'string' && ['fabric', 'forge', 'optifine', 'vanilla'].indexOf(b.loader) >= 0) i.loader = b.loader;
    ['jvm_args', 'java', 'width', 'height', 'fullscreen', 'note'].forEach(function (k) { if (b[k] !== undefined) i[k] = b[k]; });
    save(); return { instance: pub(i) };
  });
  r('POST', ID + '/delete', function (m) { var i = getInst(m[1]), l = load().instances; l.splice(l.indexOf(i), 1); save(); return { ok: true }; });
  r('POST', ID + '/launch', function () { fail('Android\'da oyun başlatılamaz; bu sürüm yalnızca arayüzdür.'); });
  r('POST', ID + '/crash/fix', NA);
  r('POST', '/crash/dismiss', OK);
  r('POST', ID + '/folder', function () { fail('Android\'da instance klasörü açılamaz.'); });
  r('POST', ID + '/icon', NA);
  r('POST', ID + '/icon/reset', function (m) { var i = getInst(m[1]); i.custom_icon = false; save(); return { ok: true }; });
  r('GET', ID + '/content', function (m) { getInst(m[1]); return { items: [], identifying: false }; });
  r('GET', ID + '/content/info', function () { fail('Dosya bulunamadı.', 404); });
  r('POST', ID + '/content/toggle', function () { fail('Dosya bulunamadı.', 404); });
  r('POST', ID + '/content/delete', function () { fail('Dosya bulunamadı.', 404); });
  r('GET', ID + '/worlds', function (m) { getInst(m[1]); return { items: [] }; });
  r('POST', ID + '/worlds/folder', NA);
  r('POST', ID + '/worlds/delete', NA);
  r('GET', ID + '/servers', function (m) { getInst(m[1]); return { items: [] }; });
  r('POST', ID + '/servers/add', NA);
  r('POST', ID + '/servers/delete', NA);

  r('GET', '/(modrinth|curseforge)/search', function (m, q) {
    if (m[1] === 'curseforge') return { hits: [], total: 0, offset: 0 };
    return mrSearch(q);
  });
  r('POST', '/(modrinth|curseforge)/install', NA);
  r('POST', '/project/version', NA);
  r('GET', '/project/info', function (m, q) {
    if (q.source === 'curseforge') fail('CurseForge için API anahtarı gerekir.');
    return mrInfo(q);
  });
  r('POST', '/modpack/install', NA);
  r('GET', '/modpack/status', function () { return { state: 'idle', message: '', progress: 0 }; });
  r('GET', '/curseforge/status', function () { return { configured: false, baked: false }; });
  r('POST', '/curseforge/key', function () { return { configured: false, baked: false }; });

  r('GET', '/account', accountInfo);
  r('POST', '/account/offline', function (m, q, b) {
    var n = str(b.name).trim(); if (!/^\w{3,16}$/.test(n)) fail('Kullanıcı adı 3-16 karakter olmalı (harf, rakam, _).');
    load().offline_name = n; save(); return accountInfo();
  });
  r('POST', '/account/mode', accountInfo);
  r('POST', '/account/logout', accountInfo);
  r('POST', '/account/device-start', function () { fail('Microsoft girişi Android sürümünde yok.'); });
  r('POST', '/account/browser-start', function () { fail('Microsoft girişi Android sürümünde yok.'); });
  r('GET', '/account/device-status', function () { return { status: 'idle', message: '' }; });
  r('POST', '/account/device-open', OK);

  r('POST', '/theme', function (m, q, b) {
    var t = str(b.theme), c = load();
    if (t === 'custom') { var col = str(b.color); if (!/^#[0-9a-fA-F]{6}$/.test(col)) fail('Geçersiz renk.'); c.accent = col.toLowerCase(); }
    else if (['aqua', 'green', 'blue', 'purple', 'pink', 'orange', 'newyear'].indexOf(t) < 0) fail('Geçersiz tema.');
    c.theme = t; save(); return { theme: t, accent: c.accent };
  });
  r('POST', '/nycfg', function (m, q, b) {
    var j = str(b.cfg); if (j.length > 4000) fail('Ayar çok uzun.');
    if (j.length) { try { JSON.parse(j); } catch (_) { fail('Geçersiz ayar.'); } }
    load().ny_cfg = j; save(); return { ok: true };
  });
  r('POST', '/gametheme', function (m, q, b) {
    var md = str(b.mode); if (['auto', 'day', 'night', 'off'].indexOf(md) < 0) fail('Geçersiz tema modu.');
    load().riven_theme = md; save(); var hr = new Date().getHours();
    return { mode: md, now: md === 'auto' ? (hr >= 7 && hr < 19 ? 'day' : 'night') : md };
  });
  r('POST', '/gameui', function (m, q, b) {
    var c = load();
    if (b.accent != null) { var a = str(b.accent).trim(); if (!/^#[0-9a-fA-F]{6}$/.test(a)) fail('Geçersiz vurgu rengi.'); c.ui_accent = a.toLowerCase(); }
    if (b.glass != null) c.ui_glass = Math.max(0, Math.min(100, parseInt(b.glass, 10) || 0));
    if (b.hud != null) c.ui_hud = !!b.hud;
    save(); return { ui_accent: c.ui_accent, ui_glass: c.ui_glass, ui_hud: c.ui_hud };
  });
  r('POST', '/lang', function (m, q, b) {
    var l = str(b.lang); if (l !== 'tr' && l !== 'en') fail('Geçersiz dil.');
    load().lang = l; save(); return { lang: l };
  });
  r('GET', '/discord', function () { var d = load().discord || {}; return { enabled: d.enabled !== false, client_id: '', show_name: d.show_name !== false, connected: false, error: '' }; });
  r('POST', '/discord', function (m, q, b) {
    var c = load(), d = c.discord || {};
    if (b.enabled != null) d.enabled = !!b.enabled; if (b.show_name != null) d.show_name = !!b.show_name;
    c.discord = d; save(); return { enabled: d.enabled !== false, client_id: '', show_name: d.show_name !== false, connected: false, error: '' };
  });
  r('GET', '/fps-boost', function () { return { status: 'idle', instance: null, message: '', steps: [] }; });
  r('POST', '/fps-boost', NA);
  r('GET', '/diagnose', function () { return { results: [], ok: true }; });
  function openUrl(u) {
    u = str(u);
    if (u.length > 2000 || u.indexOf('https://') !== 0) fail('Bu adres açılamaz.');
    try { if (window.RivenAndroid && window.RivenAndroid.open) window.RivenAndroid.open(u); else window.open(u, '_blank'); } catch (_) { /* yoksay */ }
    return { ok: true };
  }
  r('POST', '/open-link', function (m, q, b) { return openUrl(b.url); });
  r('POST', '/open-external', function (m, q, b) { return openUrl(b.url); });

  r('GET', '/friends', function () { return { friends: friendsList() }; });
  r('POST', '/friends', function (m, q, b) {
    var n = str(b.name).trim(); if (!/^\w{3,16}$/.test(n)) fail('Minecraft kullanıcı adı 3-16 karakter olmalı (harf, rakam, _).');
    var c = load(), uuid = hex32(n);
    for (var i = 0; i < c.friends.length; i++) if (c.friends[i].uuid === uuid) return { friends: friendsList(), added: false };
    c.friends.push({ uuid: uuid, name: n, premium: false, offline_uuid: uuid }); save();
    return { friends: friendsList(), added: true, premium: false };
  });
  r('POST', '/friends/remove', function (m, q, b) {
    var c = load(); c.friends = c.friends.filter(function (f) { return f.uuid !== b.uuid; }); save(); return { friends: friendsList() };
  });

  function addSkin(b) {
    var d = str(b.data_url); if (d.indexOf('data:image/png;base64,') !== 0) fail('Skin bir PNG dosyası olmalı.');
    if (d.length > 400000) fail('Dosya çok büyük.');
    var c = load(), item = { id: rid(), name: str(b.name, 'Skin').slice(0, 40) || 'Skin', slim: false, data: d };
    c.skins.push(item); save(); return item;
  }
  r('POST', '/skin/upload', function (m, q, b) { addSkin(b); return { ok: true }; });
  r('POST', '/skin/reset', function () { load().skin_active = null; save(); return { ok: true }; });
  r('GET', '/skins', skinsPublic);
  r('POST', '/skins/add', function (m, q, b) { var it = addSkin(b), res = skinsPublic(); res.added = it.id; return res; });
  r('POST', '/skins/import', NA);
  r('POST', '/skins/select', function (m, q, b) {
    var c = load(), id = b.id == null ? null : String(b.id);
    if (id !== null && !c.skins.some(function (s) { return s.id === id; })) fail('Skin bulunamadı.', 404);
    c.skin_active = id; save(); return skinsPublic();
  });
  r('POST', '/skins/delete', function (m, q, b) {
    var c = load(); c.skins = c.skins.filter(function (s) { return s.id !== b.id; });
    if (c.skin_active === b.id) c.skin_active = null; save(); return skinsPublic();
  });
  r('POST', '/skins/apply', function () { fail('Skin\'i hesaba yüklemek Android sürümünde yok.'); });

  /* ------------------------------------------------------------ fetch geçişi */
  function respond(code, obj) {
    return new Response(JSON.stringify(obj), { status: code, headers: { 'Content-Type': 'application/json; charset=utf-8' } });
  }
  function handle(url, method, bodyText) {
    var u = new URL(url, window.location.origin), path = u.pathname.slice(4), q = {};
    u.searchParams.forEach(function (v, k) { q[k] = v; });
    var body = {};
    if (method === 'POST' && bodyText) { try { var p = JSON.parse(bodyText); if (p && typeof p === 'object') body = p; } catch (_) { return Promise.resolve(respond(400, { error: 'Geçersiz JSON.' })); } }
    for (var i = 0; i < R.length; i++) {
      if (R[i][0] !== method) continue;
      var mt = R[i][1].exec(path); if (!mt) continue;
      try {
        return Promise.resolve(R[i][2](mt, q, body)).then(function (res) { return respond(200, res); },
          function (e) { return respond(e instanceof ApiError ? e.code : 500, { error: e && e.message ? e.message : 'Beklenmeyen hata.' }); });
      } catch (e) { return Promise.resolve(respond(e instanceof ApiError ? e.code : 500, { error: e && e.message ? e.message : 'Beklenmeyen hata.' })); }
    }
    return Promise.resolve(respond(404, { error: 'Bulunamadı.' }));
  }

  var rawFetch = window.fetch.bind(window);
  window.__rawFetch = rawFetch;
  window.fetch = function (input, init) {
    try {
      var url = typeof input === 'string' ? input : (input && input.url) || '';
      var path = new URL(url, window.location.origin).pathname;
      if (new URL(url, window.location.origin).origin === window.location.origin && path.indexOf('/api/') === 0) {
        var method = ((init && init.method) || (input && input.method) || 'GET').toUpperCase();
        return handle(url, method, init && typeof init.body === 'string' ? init.body : '');
      }
    } catch (_) { /* gerçek fetch'e düş */ }
    return rawFetch(input, init);
  };

  /* Kayıtlı skin: <img src="/skin/Ad.png"> isteklerini data URL ile karşılamak için yardımcı */
  window.__rivenActiveSkin = function () {
    var c = load(); for (var i = 0; i < c.skins.length; i++) if (c.skins[i].id === c.skin_active) return c.skins[i].data;
    return null;
  };
})();
