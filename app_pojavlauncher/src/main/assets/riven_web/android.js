/* Riven Android köprüsü: /api/... isteklerini WebView içindeki Java tarafına (RivenNative) yönlendirir. */
(function () {
  'use strict';
  document.documentElement.classList.add('android');
  // Telefon düzeni: size.css / home-glass.css masaüstü kuralları body:not(.mob) ile yazılmış; bu sınıf olmadan yan çubuk ve ızgara bozuluyordu.
  (function () {
    const add = function () { if (document.body) document.body.classList.add('mob'); };
    if (document.body) add(); else document.addEventListener('DOMContentLoaded', add);
  })();
  const pending = new Map();
  let seq = 0;
  window.__rivenCb = function (id, code, body) {
    const p = pending.get(id);
    if (!p) return;
    pending.delete(id);
    p(code, body);
  };
  const realFetch = window.fetch ? window.fetch.bind(window) : null;
  window.fetch = function (input, init) {
    const url = typeof input === 'string' ? input : (input && input.url) || '';
    if (url.indexOf('/api/') !== 0) return realFetch ? realFetch(input, init) : Promise.reject(new Error('fetch yok'));
    const method = ((init && init.method) || 'GET').toUpperCase();
    const body = init && init.body ? String(init.body) : '';
    return new Promise(function (resolve, reject) {
      if (!window.RivenNative) { reject(new Error('Köprü hazır değil')); return; }
      const id = 'r' + (++seq);
      pending.set(id, function (code, text) {
        if (code === 401) { try { if (location.hash !== '#/account') location.hash = '#/account'; } catch (e) {} }
        resolve(new Response(text, { status: code, headers: { 'Content-Type': 'application/json' } }));
      });
      try { window.RivenNative.request(id, method, url.slice(4), body); }
      catch (e) { pending.delete(id); reject(e); }
    });
  };
  // Dokunmatik: çift dokunma yakınlaştırmasını ve uzun basma menüsünü kapat
  document.addEventListener('contextmenu', function (e) { e.preventDefault(); });
})();
