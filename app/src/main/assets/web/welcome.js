/**
 * Welcome - First Run Welcome Screen
 */

(function() {
  'use strict';

  let welcomeShown = false;

  window.Welcome = {
    show() {
      if (welcomeShown) return;
      welcomeShown = true;

      const themes = Object.keys(THEMES || { aqua: ['Turkuaz', '#22d3ee'] });
      let selectedTheme = 0;

      const content = h('div', { style: 'text-align:center;max-width:400px' },
        h('div', { class: 'welcome-logo' }, h('div', { class: 'ic', style: 'width:64px;height:64px;color:white' }, ICONS.package ? '' : '')),
        h('h2', { style: 'margin:16px 0 8px;font-size:1.5rem' }, 'Riven Launcher\'a Hoş Geldiniz'),
        h('p', { class: 'muted', style: 'margin-bottom:24px' }, 'Modern, hızlı ve özelleştirilebilir Minecraft launcher.'),
        h('div', { class: 'swatches', style: 'justify-content:center;margin-bottom:24px' },
          themes.map((theme, i) => h('div', { 
            class: 'swatch' + (i === 0 ? ' sel' : ''), 
            style: `background:${grad(i)}`, 
            onclick: (e) => { 
              document.querySelectorAll('.swatch').forEach(x => x.classList.remove('sel')); 
              e.target.classList.add('sel'); 
              selectedTheme = i; 
              applyTheme(theme); 
            } 
          })))
      );

      const close = openModal('Hoş Geldiniz', content, [
        { label: 'Devam Et', cls: 'primary', fn: (c) => { 
          c(); 
          localStorage.setItem('riven_welcome_seen', 'true');
          // Initialize with selected theme
          applyTheme(themes[selectedTheme]);
        } }
      ]);
    },

    reset() {
      welcomeShown = false;
      localStorage.removeItem('riven_welcome_seen');
    }
  };

  // Check on load
  document.addEventListener('DOMContentLoaded', () => {
    if (!localStorage.getItem('riven_welcome_seen')) {
      setTimeout(() => Welcome.show(), 500);
    }
  });
})();