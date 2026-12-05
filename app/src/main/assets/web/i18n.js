/**
 * i18n - Internationalization for Riven Launcher
 * Supports Turkish (default) and English
 */

(function() {
  'use strict';

  const translations = {
    tr: {
      // General
      'app.name': 'Riven Launcher',
      'app.version': 'Sürüm',
      'loading': 'Yükleniyor...',
      'ready': 'Hazır',
      'error': 'Hata',
      'success': 'Başarılı',
      'warning': 'Uyarı',
      'info': 'Bilgi',
      'ok': 'Tamam',
      'cancel': 'İptal',
      'save': 'Kaydet',
      'delete': 'Sil',
      'edit': 'Düzenle',
      'create': 'Oluştur',
      'launch': 'Başlat',
      'play': 'Oyna',
      'close': 'Kapat',
      'minimize': 'Küçült',
      'maximize': 'Büyüt',
      'folder': 'Klasör',
      'settings': 'Ayarlar',
      'back': 'Geri',
      'next': 'İleri',
      'yes': 'Evet',
      'no': 'Hayır',
      'confirm': 'Onayla',
      'search': 'Ara',
      'filter': 'Filtrele',
      'sort': 'Sırala',
      'refresh': 'Yenile',
      'retry': 'Tekrar Dene',
      'skip': 'Atla',
      'done': 'Bitti',

      // Status
      'status.connecting': 'Bağlanıyor...',
      'status.connected': 'Bağlı',
      'status.disconnected': 'Bağlantı kesildi',
      'status.preparing': 'Hazırlanıyor...',
      'status.downloading': 'İndiriliyor...',
      'status.installing': 'Kuruluyor...',
      'status.launching': 'Başlatılıyor...',
      'status.running': 'Çalışıyor',
      'status.stopped': 'Durduruldu',
      'status.error': 'Hata oluştu',
      'status.idle': 'Beklemede',

      // Navigation
      'nav.home': 'Ana Sayfa',
      'nav.instances': 'Instance\'lar',
      'nav.browse': 'Keşfet',
      'nav.console': 'Konsol',
      'nav.afk': 'Parkur',
      'nav.account': 'Hesap',
      'nav.settings': 'Ayarlar',

      // Instance
      'instance.name': 'İsim',
      'instance.version': 'Minecraft Sürümü',
      'instance.loader': 'Mod Yükleyici',
      'instance.ram': 'RAM',
      'instance.icon': 'İkon',
      'instance.color': 'Renk',
      'instance.create': 'Instance Oluştur',
      'instance.delete': 'Instance Sil',
      'instance.update': 'Güncelle',
      'instance.launch': 'Başlat',
      'instance.repair': 'Onar ve Başlat',
      'instance.folder': 'Klasörü Aç',
      'instance.no_instances': 'Henüz instance yok',
      'instance.create_first': 'İlk instance\'ını oluştur',
      'instance.last_played': 'Son oynanan',
      'instance.never_played': 'Hiç oynanmadı',
      'instance.mods': 'Modlar',
      'instance.resourcepacks': 'Resource Pack',
      'instance.shaders': 'Shader',
      'instance.worlds': 'Dünyalar',
      'instance.servers': 'Sunucular',

      // Account
      'account.title': 'Hesap',
      'account.sign_in': 'Giriş Yap',
      'account.sign_out': 'Çıkış Yap',
      'account.add': 'Hesap Ekle',
      'account.manage': 'Hesapları Yönet',
      'account.microsoft': 'Microsoft Hesabı',
      'account.offline': 'Çevrimdışı Hesap',
      'account.username': 'Kullanıcı Adı',
      'account.password': 'Parola',
      'account.email': 'E-posta',
      'account.skin': 'Skin',
      'account.cape': 'Pelere',
      'account.type': 'Hesap Türü',
      'account.switch': 'Hesap Değiştir',
      'account.remove': 'Hesabı Kaldır',
      'account.primary': 'Birincil Hesap',
      'account.offline_name': 'Çevrimdışı İsim',
      'account.offline_name_hint': '3-16 karakter (harf, rakam, _)',
      'account.offline_name_invalid': 'Geçersiz isim formatı',
      'account.auth_failed': 'Kimlik doğrulama başarısız',
      'account.auth_success': 'Başarıyla giriş yapıldı',
      'account.no_accounts': 'Henüz hesap yok',
      'account.add_first': 'İlk hesabı ekle',

      // Auth
      'auth.microsoft_title': 'Microsoft ile Giriş',
      'auth.microsoft_desc': 'Skin, Realm ve çoklu oyun için Microsoft hesabınızla giriş yapın',
      'auth.offline_title': 'Çevrimdışı Hesap',
      'auth.offline_desc': 'Microsoft hesabı olmadan yerel olarak oynayın',
      'auth.device_code': 'Cihaz Kodu',
      'auth.enter_code': 'Kodu Girin',
      'auth.open_browser': 'Tarayıcıda Aç',
      'auth.waiting': 'Giriş bekleniyor...',
      'auth.expired': 'Kod süresi doldu',
      'auth.cancelled': 'Giriş iptal edildi',
      'auth.error': 'Giriş hatası',

      // Mods/Content
      'mods.title': 'Modlar',
      'mods.add': 'Mod Ekle',
      'mods.remove': 'Mod Kaldır',
      'mods.enable': 'Etkinleştir',
      'mods.disable': 'Devre Dışı Bırak',
      'mods.update': 'Güncelle',
      'mods.search': 'Mod Ara',
      'mods.installed': 'Kurulu',
      'mods.available': 'Mevcut',
      'mods.categories': 'Kategoriler',
      'mods.versions': 'Sürümler',
      'mods.dependencies': 'Bağımlılıklar',
      'mods.incompatible': 'Uyumsuz',
      'mods.require_forge': 'Forge Gerekli',
      'mods.require_fabric': 'Fabric Gerekli',

      'resourcepacks.title': 'Resource Pack\'ler',
      'resourcepacks.add': 'Resource Pack Ekle',
      'resourcepacks.remove': 'Kaldır',
      'resourcepacks.enable': 'Etkinleştir',
      'resourcepacks.disable': 'Devre Dışı Bırak',

      'shaders.title': 'Shader\'lar',
      'shaders.add': 'Shader Ekle',
      'shaders.remove': 'Kaldır',
      'shaders.enable': 'Etkinleştir',
      'shaders.disable': 'Devre Dışı Bırak',

      'worlds.title': 'Dünyalar',
      'worlds.add': 'Dünya İndir',
      'worlds.remove': 'Sil',
      'worlds.backup': 'Yedekle',
      'worlds.restore': 'Geri Yükle',
      'worlds.folder': 'Saves Klasörü',

      'servers.title': 'Sunucular',
      'servers.add': 'Sunucu Ekle',
      'servers.remove': 'Sil',
      'servers.connect': 'Bağlan',
      'servers.copy': 'Adresi Kopyala',
      'servers.name': 'Sunucu Adı',
      'servers.address': 'Sunucu Adresi',
      'servers.address_hint': 'play.example.com veya IP:PORT',

      // Browse
      'browse.title': 'Keşfet',
      'browse.modrinth': 'Modrinth',
      'browse.curseforge': 'CurseForge',
      'browse.search': 'Ara...',
      'browse.categories': 'Kategoriler',
      'browse.sort': 'Sırala',
      'browse.sort.relevance': 'İlgili',
      'browse.sort.downloads': 'En Çok İndirilen',
      'browse.sort.updated': 'Son Güncellenen',
      'browse.sort.newest': 'En Yeni',
      'browse.load_more': 'Daha Fazla Yükle',
      'browse.no_results': 'Sonuç bulunamadı',
      'browse.install': 'Kur',
      'browse.installing': 'Kuruluyor...',
      'browse.installed': 'Kuruldu',
      'browse.version': 'Sürüm',
      'browse.downloads': 'İndirme',
      'browse.updated': 'Güncellendi',

      // Settings
      'settings.title': 'Ayarlar',
      'settings.general': 'Genel',
      'settings.appearance': 'Görünüm',
      'settings.game': 'Oyun',
      'settings.touch': 'Dokunmatik',
      'settings.graphics': 'Grafik',
      'settings.advanced': 'Gelişmiş',
      'settings.about': 'Hakkında',

      'settings.theme': 'Tema',
      'settings.accent_color': 'Vurgu Rengi',
      'settings.language': 'Dil',
      'settings.ui_glass': 'UI Cam Opaklığı',
      'settings.ui_hud': 'Oyun İçi HUD',
      'settings.game_theme': 'Oyun Teması',
      'settings.default_ram': 'Varsayılan RAM',
      'settings.default_loader': 'Varsayılan Yükleyici',
      'settings.java_args': 'Java Argümanları',
      'settings.auto_update': 'Otomatik Güncelleme',
      'settings.show_console': 'Konsol Göster',
      'settings.touch_controls': 'Dokunmatik Kontroller',
      'settings.gyro': 'Jiroskop',
      'settings.virtual_mouse': 'Sanal Fare',
      'settings.renderer': 'Renderlayıcı',
      'settings.use_angle': 'ANGLE Kullan',
      'settings.force_gles': 'OpenGL ES Zorla',
      'settings.curseforge_key': 'CurseForge API Anahtarı',
      'settings.microsoft_client_id': 'Microsoft Client ID',
      'settings.clear_cache': 'Önbelleği Temizle',
      'settings.reset': 'Ayarları Sıfırla',

      'settings.version': 'Sürüm',
      'settings.licenses': 'Lisanslar',
      'settings.github': 'GitHub',
      'settings.discord': 'Discord',

      // Dialogs
      'dialog.confirm_delete': 'Bu öğeyi silmek istediğinizden emin misiniz?',
      'dialog.confirm_delete_instance': 'Bu instance ve tüm verileri silinecek. Emin misiniz?',
      'dialog.confirm_delete_world': 'Bu dünya kalıcı olarak silinecek. Emin misiniz?',
      'dialog.confirm_delete_server': 'Bu sunucu listeden kaldırılacak. Emin misiniz?',
      'dialog.confirm_clear_cache': 'Tüm önbellek dosyaları silinecek. Emin misiniz?',
      'dialog.confirm_reset': 'Tüm ayarlar varsayılana döndürülecek. Emin misiniz?',
      'dialog.crash_title': 'Oyun Çöktü',
      'dialog.crash_fix': 'Sorunu otomatik düzeltmek ister misiniz?',
      'dialog.crash_details': 'Teknik detaylar',
      'dialog.crash_folder': 'Klasörü Aç',
      'dialog.crash_dismiss': 'Kapat',

      // Toast/Notifications
      'toast.instance_created': 'Instance oluşturuldu',
      'toast.instance_deleted': 'Instance silindi',
      'toast.instance_updated': 'Instance güncellendi',
      'toast.instance_launched': 'Başlatılıyor...',
      'toast.launch_failed': 'Başlatma başarısız',
      'toast.mod_installed': 'Mod kuruldu',
      'toast.mod_removed': 'Mod kaldırıldı',
      'toast.mod_enabled': 'Mod etkinleştirildi',
      'toast.mod_disabled': 'Mod devre dışı bırakıldı',
      'toast.server_added': 'Sunucu eklendi',
      'toast.server_removed': 'Sunucu silindi',
      'toast.account_added': 'Hesap eklendi',
      'toast.account_removed': 'Hesap kaldırıldı',
      'toast.account_switched': 'Hesap değiştirildi',
      'toast.settings_saved': 'Ayarlar kaydedildi',
      'toast.settings_reset': 'Ayarlar sıfırlandı',
      'toast.cache_cleared': 'Önbellek temizlendi',
      'toast.copied': 'Kopyalandı',
      'toast.download_started': 'İndirme başladı',
      'toast.download_complete': 'İndirme tamamlandı',
      'toast.error': 'Bir hata oluştu',

      // Errors
      'error.network': 'Ağ hatası. Bağlantınızı kontrol edin.',
      'error.permission': 'İzin reddedildi.',
      'error.storage': 'Depolama alanı kullanılamıyor.',
      'error.not_found': 'Bulunamadı.',
      'error.invalid_input': 'Geçersiz giriş.',
      'error.unknown': 'Bilinmeyen bir hata oluştu.',

      // Time
      'time.just_now': 'Az önce',
      'time.minutes_ago': '{count} dakika önce',
      'time.hours_ago': '{count} saat önce',
      'time.days_ago': '{count} gün önce',
      'time.never': 'Hiç oynanmadı',

      // Units
      'unit.mb': 'MB',
      'unit.gb': 'GB',
      'unit.kb': 'KB',
      'unit.fps': 'FPS',
      'unit.ms': 'ms',
    },
    en: {
      'app.name': 'Riven Launcher',
      'app.version': 'Version',
      'loading': 'Loading...',
      'ready': 'Ready',
      'error': 'Error',
      'success': 'Success',
      'warning': 'Warning',
      'info': 'Info',
      'ok': 'OK',
      'cancel': 'Cancel',
      'save': 'Save',
      'delete': 'Delete',
      'edit': 'Edit',
      'create': 'Create',
      'launch': 'Launch',
      'play': 'Play',
      'close': 'Close',
      'minimize': 'Minimize',
      'maximize': 'Maximize',
      'folder': 'Folder',
      'settings': 'Settings',
      'back': 'Back',
      'next': 'Next',
      'yes': 'Yes',
      'no': 'No',
      'confirm': 'Confirm',
      'search': 'Search',
      'filter': 'Filter',
      'sort': 'Sort',
      'refresh': 'Refresh',
      'retry': 'Retry',
      'skip': 'Skip',
      'done': 'Done',

      'status.connecting': 'Connecting...',
      'status.connected': 'Connected',
      'status.disconnected': 'Disconnected',
      'status.preparing': 'Preparing...',
      'status.downloading': 'Downloading...',
      'status.installing': 'Installing...',
      'status.launching': 'Launching...',
      'status.running': 'Running',
      'status.stopped': 'Stopped',
      'status.error': 'Error occurred',
      'status.idle': 'Idle',

      'nav.home': 'Home',
      'nav.instances': 'Instances',
      'nav.browse': 'Browse',
      'nav.console': 'Console',
      'nav.afk': 'AFK',
      'nav.account': 'Account',
      'nav.settings': 'Settings',

      'instance.name': 'Name',
      'instance.version': 'Minecraft Version',
      'instance.loader': 'Mod Loader',
      'instance.ram': 'RAM',
      'instance.icon': 'Icon',
      'instance.color': 'Color',
      'instance.create': 'Create Instance',
      'instance.delete': 'Delete Instance',
      'instance.update': 'Update',
      'instance.launch': 'Launch',
      'instance.repair': 'Repair & Launch',
      'instance.folder': 'Open Folder',
      'instance.no_instances': 'No instances yet',
      'instance.create_first': 'Create your first instance',
      'instance.last_played': 'Last played',
      'instance.never_played': 'Never played',
      'instance.mods': 'Mods',
      'instance.resourcepacks': 'Resource Packs',
      'instance.shaders': 'Shaders',
      'instance.worlds': 'Worlds',
      'instance.servers': 'Servers',

      'account.title': 'Account',
      'account.sign_in': 'Sign In',
      'account.sign_out': 'Sign Out',
      'account.add': 'Add Account',
      'account.manage': 'Manage Accounts',
      'account.microsoft': 'Microsoft Account',
      'account.offline': 'Offline Account',
      'account.username': 'Username',
      'account.password': 'Password',
      'account.email': 'Email',
      'account.skin': 'Skin',
      'account.cape': 'Cape',
      'account.type': 'Account Type',
      'account.switch': 'Switch Account',
      'account.remove': 'Remove Account',
      'account.primary': 'Primary Account',
      'account.offline_name': 'Offline Name',
      'account.offline_name_hint': '3-16 chars (letters, numbers, _)',
      'account.offline_name_invalid': 'Invalid name format',
      'account.auth_failed': 'Authentication failed',
      'account.auth_success': 'Successfully signed in',
      'account.no_accounts': 'No accounts yet',
      'account.add_first': 'Add your first account',

      'auth.microsoft_title': 'Sign in with Microsoft',
      'auth.microsoft_desc': 'Sign in with Microsoft for skins, realms, and multiplayer',
      'auth.offline_title': 'Offline Account',
      'auth.offline_desc': 'Play locally without a Microsoft account',
      'auth.device_code': 'Device Code',
      'auth.enter_code': 'Enter Code',
      'auth.open_browser': 'Open in Browser',
      'auth.waiting': 'Waiting for login...',
      'auth.expired': 'Code expired',
      'auth.cancelled': 'Login cancelled',
      'auth.error': 'Login error',

      'mods.title': 'Mods',
      'mods.add': 'Add Mod',
      'mods.remove': 'Remove Mod',
      'mods.enable': 'Enable',
      'mods.disable': 'Disable',
      'mods.update': 'Update',
      'mods.search': 'Search Mods',
      'mods.installed': 'Installed',
      'mods.available': 'Available',
      'mods.categories': 'Categories',
      'mods.versions': 'Versions',
      'mods.dependencies': 'Dependencies',
      'mods.incompatible': 'Incompatible',
      'mods.require_forge': 'Requires Forge',
      'mods.require_fabric': 'Requires Fabric',

      'resourcepacks.title': 'Resource Packs',
      'resourcepacks.add': 'Add Resource Pack',
      'resourcepacks.remove': 'Remove',
      'resourcepacks.enable': 'Enable',
      'resourcepacks.disable': 'Disable',

      'shaders.title': 'Shaders',
      'shaders.add': 'Add Shader',
      'shaders.remove': 'Remove',
      'shaders.enable': 'Enable',
      'shaders.disable': 'Disable',

      'worlds.title': 'Worlds',
      'worlds.add': 'Download World',
      'worlds.remove': 'Delete',
      'worlds.backup': 'Backup',
      'worlds.restore': 'Restore',
      'worlds.folder': 'Saves Folder',

      'servers.title': 'Servers',
      'servers.add': 'Add Server',
      'servers.remove': 'Remove',
      'servers.connect': 'Connect',
      'servers.copy': 'Copy Address',
      'servers.name': 'Server Name',
      'servers.address': 'Server Address',
      'servers.address_hint': 'play.example.com or IP:PORT',

      'browse.title': 'Browse',
      'browse.modrinth': 'Modrinth',
      'browse.curseforge': 'CurseForge',
      'browse.search': 'Search...',
      'browse.categories': 'Categories',
      'browse.sort': 'Sort',
      'browse.sort.relevance': 'Relevance',
      'browse.sort.downloads': 'Most Downloaded',
      'browse.sort.updated': 'Recently Updated',
      'browse.sort.newest': 'Newest',
      'browse.load_more': 'Load More',
      'browse.no_results': 'No results found',
      'browse.install': 'Install',
      'browse.installing': 'Installing...',
      'browse.installed': 'Installed',
      'browse.version': 'Version',
      'browse.downloads': 'Downloads',
      'browse.updated': 'Updated',

      'settings.title': 'Settings',
      'settings.general': 'General',
      'settings.appearance': 'Appearance',
      'settings.game': 'Game',
      'settings.touch': 'Touch',
      'settings.graphics': 'Graphics',
      'settings.advanced': 'Advanced',
      'settings.about': 'About',

      'settings.theme': 'Theme',
      'settings.accent_color': 'Accent Color',
      'settings.language': 'Language',
      'settings.ui_glass': 'UI Glass Opacity',
      'settings.ui_hud': 'In-Game HUD',
      'settings.game_theme': 'Game Theme',
      'settings.default_ram': 'Default RAM',
      'settings.default_loader': 'Default Loader',
      'settings.java_args': 'Java Arguments',
      'settings.auto_update': 'Auto Update',
      'settings.show_console': 'Show Console',
      'settings.touch_controls': 'Touch Controls',
      'settings.gyro': 'Gyroscope',
      'settings.virtual_mouse': 'Virtual Mouse',
      'settings.renderer': 'Renderer',
      'settings.use_angle': 'Use ANGLE',
      'settings.force_gles': 'Force OpenGL ES',
      'settings.curseforge_key': 'CurseForge API Key',
      'settings.microsoft_client_id': 'Microsoft Client ID',
      'settings.clear_cache': 'Clear Cache',
      'settings.reset': 'Reset Settings',

      'settings.version': 'Version',
      'settings.licenses': 'Licenses',
      'settings.github': 'GitHub',
      'settings.discord': 'Discord',

      'dialog.confirm_delete': 'Are you sure you want to delete this item?',
      'dialog.confirm_delete_instance': 'This instance and all its data will be deleted. Are you sure?',
      'dialog.confirm_delete_world': 'This world will be permanently deleted. Are you sure?',
      'dialog.confirm_delete_server': 'This server will be removed from the list. Are you sure?',
      'dialog.confirm_clear_cache': 'All cached files will be deleted. Are you sure?',
      'dialog.confirm_reset': 'All settings will be reset to defaults. Are you sure?',
      'dialog.crash_title': 'Game Crashed',
      'dialog.crash_fix': 'Do you want to automatically fix the issue?',
      'dialog.crash_details': 'Technical details',
      'dialog.crash_folder': 'Open Folder',
      'dialog.crash_dismiss': 'Dismiss',

      'toast.instance_created': 'Instance created',
      'toast.instance_deleted': 'Instance deleted',
      'toast.instance_updated': 'Instance updated',
      'toast.instance_launched': 'Launching...',
      'toast.launch_failed': 'Launch failed',
      'toast.mod_installed': 'Mod installed',
      'toast.mod_removed': 'Mod removed',
      'toast.mod_enabled': 'Mod enabled',
      'toast.mod_disabled': 'Mod disabled',
      'toast.server_added': 'Server added',
      'toast.server_removed': 'Server removed',
      'toast.account_added': 'Account added',
      'toast.account_removed': 'Account removed',
      'toast.account_switched': 'Account switched',
      'toast.settings_saved': 'Settings saved',
      'toast.settings_reset': 'Settings reset',
      'toast.cache_cleared': 'Cache cleared',
      'toast.copied': 'Copied',
      'toast.download_started': 'Download started',
      'toast.download_complete': 'Download complete',
      'toast.error': 'An error occurred',

      'error.network': 'Network error. Check your connection.',
      'error.permission': 'Permission denied.',
      'error.storage': 'Storage not available.',
      'error.not_found': 'Not found.',
      'error.invalid_input': 'Invalid input.',
      'error.unknown': 'An unknown error occurred.',

      'time.just_now': 'Just now',
      'time.minutes_ago': '{count} minutes ago',
      'time.hours_ago': '{count} hours ago',
      'time.days_ago': '{count} days ago',
      'time.never': 'Never played',

      'unit.mb': 'MB',
      'unit.gb': 'GB',
      'unit.kb': 'KB',
      'unit.fps': 'FPS',
      'unit.ms': 'ms',
    }
  };

  let currentLang = 'tr';
  let listeners = [];

  function tr(key, params = {}) {
    const dict = translations[currentLang] || translations.tr;
    let text = dict[key] || key;
    
    // Replace parameters
    Object.entries(params).forEach(([k, v]) => {
      text = text.replace(new RegExp('\\{' + k + '\\}', 'g'), v);
    });
    
    return text;
  }

  function setLang(lang) {
    if (translations[lang]) {
      currentLang = lang;
      document.documentElement.lang = lang;
      listeners.forEach(cb => cb(lang));
      // Update all elements with data-i18n
      document.querySelectorAll('[data-i18n]').forEach(el => {
        const key = el.getAttribute('data-i18n');
        const params = JSON.parse(el.getAttribute('data-i18n-params') || '{}');
        el.textContent = tr(key, params);
      });
      // Update placeholders
      document.querySelectorAll('[data-i18n-placeholder]').forEach(el => {
        const key = el.getAttribute('data-i18n-placeholder');
        el.placeholder = tr(key);
      });
      // Update titles
      document.querySelectorAll('[data-i18n-title]').forEach(el => {
        const key = el.getAttribute('data-i18n-title');
        el.title = tr(key);
      });
    }
  }

  function getLang() {
    return currentLang;
  }

  function onLangChange(callback) {
    listeners.push(callback);
    return () => {
      listeners = listeners.filter(cb => cb !== callback);
    };
  }

  // Auto-detect language
  function detectLanguage() {
    const saved = localStorage.getItem('riven_lang');
    if (saved && translations[saved]) {
      return saved;
    }
    const navLang = navigator.language.toLowerCase();
    if (navLang.startsWith('tr')) return 'tr';
    if (navLang.startsWith('en')) return 'en';
    return 'tr';
  }

  // Initialize
  document.addEventListener('DOMContentLoaded', () => {
    setLang(detectLanguage());
  });

  // Export
  window.i18n = {
    tr,
    setLang,
    getLang,
    onLangChange,
    translations
  };
})();