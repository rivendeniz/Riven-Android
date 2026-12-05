/* Riven Android: hesap (Microsoft + çevrimdışı), otomatik FPS ayarı ve yerel Amethyst ekranları. */
(function () {
  'use strict';
  const el = (tag, props, ...kids) => h(tag, props, ...kids);
  const post = (path, body) => api(path, { method: 'POST', body: body || {} });
  const fail = (e) => toast(e && e.message ? e.message : String(e), 'error');
  const MODES = [['auto', 'Otomatik (telefona göre)'], ['maxfps', 'Maksimum FPS'], ['balanced', 'Dengeli'], ['quality', 'Kalite']];

  function accountsPanel(a) {
    const list = el('div', { style: 'display:flex;flex-direction:column;gap:8px' });
    const accs = a.accounts || [];
    if (!accs.length) list.append(el('p', { class: 'muted', style: 'margin:0' }, 'Henüz hesap yok. Aşağıdan çevrimdışı oyuncu adı gir ya da Microsoft ile giriş yap.'));
    accs.forEach((x) => {
      const row = el('div', { class: 'rv-acc' },
        el('b', {}, x.name),
        el('span', { class: 'chip' + (x.mode === 'microsoft' ? ' green' : '') }, x.mode === 'microsoft' ? 'Microsoft' : x.mode === 'demo' ? 'Demo' : 'Çevrimdışı'),
        x.selected ? el('span', { class: 'chip green' }, 'Seçili')
          : el('button', { class: 'btn small primary', onclick: async () => { try { await post('/account/select', { name: x.name }); route(); } catch (e) { fail(e); } } }, 'Seç'),
        el('button', { class: 'btn small danger', onclick: async () => { try { await post('/account/delete', { name: x.name }); route(); } catch (e) { fail(e); } } }, 'Sil'));
      list.append(row);
    });
    const name = el('input', { class: 'input', placeholder: 'Oyuncu adı (3-16, harf/rakam/_)', maxlength: 16, value: a.offline_name && a.offline_name !== 'Oyuncu' ? a.offline_name : '' });
    return el('div', { class: 'panel form rv-card' },
      el('h3', { class: 'section-title' }, 'Hesaplar'), list,
      el('h3', { class: 'section-title', style: 'margin-top:8px' }, 'Çevrimdışı giriş'),
      el('p', { class: 'muted', style: 'margin:0' }, 'Hesap gerekmez: tek kişilik dünyalar ve çevrimdışı (cracked) sunucular için. Premium sunuculara girmez.'),
      el('div', { class: 'rv-row' }, name,
        el('button', { class: 'btn primary', onclick: async () => { try { await post('/account/offline', { name: name.value }); toast('Çevrimdışı hesap seçildi'); route(); } catch (e) { fail(e); } } }, 'Çevrimdışı gir')),
      el('h3', { class: 'section-title', style: 'margin-top:8px' }, 'Microsoft ile giriş'),
      el('p', { class: 'muted', style: 'margin:0' }, 'Premium sunucular ve skin için. Microsoft giriş sayfası açılır; bitince buraya dönersin.'),
      el('button', { class: 'btn primary', style: 'align-self:flex-start', onclick: async () => { try { await post('/account/microsoft-native'); } catch (e) { fail(e); } } }, 'Microsoft ile giriş yap'));
  }

  async function perfPanel() {
    let p;
    try { p = await api('/perf'); } catch (e) { return el('div', { class: 'panel form rv-card' }, el('h3', { class: 'section-title' }, 'FPS ayarı'), el('p', { class: 'notice' }, e.message)); }
    const s = p.settings || {};
    const kv = (k, v) => el('div', {}, el('div', { class: 'rv-k' }, k), el('div', { class: 'rv-v' }, String(v)));
    const sel = el('select', { class: 'input' }, ...MODES.map((m) => el('option', { value: m[0], selected: p.mode === m[0] }, m[1])));
    const auto = el('input', { type: 'checkbox' }); auto.checked = !!p.auto_tune;
    const save = async (apply) => {
      try { await post('/perf', { mode: sel.value, auto_tune: auto.checked, apply_now: !!apply }); toast(apply ? 'Ayarlar uygulandı' : 'Kaydedildi'); route(); } catch (e) { fail(e); }
    };
    return el('div', { class: 'panel form rv-card' },
      el('h3', { class: 'section-title' }, 'Otomatik FPS ayarı'),
      el('p', { class: 'muted', style: 'margin:0' }, 'Telefonunun RAM, işlemci, ekran kartı ve ekranına göre RAM, çözünürlük, çizici, mesafe ve efektleri kendisi ayarlar. Her oyun başlatışında uygulanır.'),
      el('div', { class: 'rv-grid' },
        kv('Cihaz', p.model), kv('İşlemci', (p.soc || '?') + ' • ' + p.cores + ' çekirdek' + (p.max_ghz ? ' • ' + p.max_ghz + ' GHz' : '')),
        kv('Ekran kartı', p.gpu || '?'), kv('RAM', p.ram_mb + ' MB'), kv('Ekran', p.screen + ' • ' + p.refresh_hz + ' Hz'),
        kv('Vulkan', p.vulkan ? 'Var' : 'Yok'), kv('Performans sınıfı', p.tier + ' (puan ' + p.score + ')')),
      el('div', { class: 'rv-grid' },
        kv('Java RAM', s.ram_mb + ' MB'), kv('Çözünürlük', '%' + s.resolution_pct), kv('Çizici', s.renderer || 'varsayılan'),
        kv('Çizim mesafesi', s.render_distance), kv('FPS sınırı', s.max_fps), kv('Sodium', s.sodium ? 'Açık' : 'Kapalı')),
      el('label', {}, 'Mod', sel),
      el('label', { class: 'rv-row' }, auto, 'Oyun başlarken otomatik uygula'),
      el('div', { class: 'rv-row' },
        el('button', { class: 'btn primary', onclick: () => save(true) }, 'Şimdi ayarla'),
        el('button', { class: 'btn', onclick: () => save(false) }, 'Kaydet'),
        el('button', { class: 'btn', onclick: () => fpsBoost() }, icon('bolt', 15), 'FPS BOOST kur')));
  }

  function nativeCard() {
    const b = (label, scr) => el('button', { class: 'btn', onclick: async () => { try { await post('/native/' + scr); } catch (e) { fail(e); } } }, label);
    return el('div', { class: 'panel form rv-card' },
      el('h3', { class: 'section-title' }, 'Gelişmiş (Amethyst motoru)'),
      el('p', { class: 'muted', style: 'margin:0' }, 'Forge / NeoForge / Quilt kurulumu, .jar mod yükleyici, modpack içe aktarma, kontrol düzeni ve çizici ayarları Amethyst ekranlarındadır. Oradan kurulan profiller buradaki listeye otomatik eklenir. Geri dönmek için sol üstteki ev simgesine bas.'),
      el('div', { class: 'rv-row' },
        b('Forge / NeoForge / Quilt kur', 'profile-types'), b('Mod yükleyici (.jar)', 'installer'),
        b('Modpack içe aktar', 'modpack-import'), b('Ayarlar ve kontroller', 'settings')));
  }

  const origAccount = window.pageAccount;
  window.pageAccount = async function () {
    let nodes = null;
    try { nodes = await origAccount(); } catch (e) { nodes = null; }
    let a;
    try { a = await api('/account'); } catch (e) { a = { accounts: [] }; }
    const mine = [accountsPanel(a), await perfPanel(), nativeCard()];
    if (nodes && nodes[1] && nodes[1].querySelector) {
      const box = nodes[1];
      const cols = box.querySelector('.acc-cols');
      if (cols) cols.remove();
      box.prepend(...mine);
      return nodes;
    }
    return [el('header', { class: 'page-head' }, el('div', {}, el('h1', {}, 'Riven Launcher'), el('p', { class: 'sub' }, 'Hesap ve performans'))),
      el('div', { style: 'display:flex;flex-direction:column;gap:18px' }, ...mine)];
  };

  // Zayıf / orta cihazlarda ağır cam efektlerini kapat (FPS ve pil için)
  api('/perf').then((p) => {
    if (p && (p.device_tier === 'LOW' || p.device_tier === 'MID')) {
      document.documentElement.classList.add('lite');
      if (window.rivenGlass) window.rivenGlass(false);
    }
  }).catch(() => {});
})();
