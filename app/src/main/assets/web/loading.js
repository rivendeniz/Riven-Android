/**
 * Loading - Loading Screen and Progress Management
 */

(function() {
  'use strict';

  // Loading overlay
  const overlay = document.createElement('div');
  overlay.className = 'loading-overlay';
  overlay.innerHTML = `
    <div class="loading-spinner"></div>
    <div class="loading-text">Yükleniyor...</div>
    <div class="loading-progress"><div class="loading-progress-bar"></div></div>
  `;
  document.body.appendChild(overlay);

  const textEl = overlay.querySelector('.loading-text');
  const progressBar = overlay.querySelector('.loading-progress-bar');

  let loadingCount = 0;
  let currentProgress = 0;

  window.Loading = {
    show(message = 'Yükleniyor...') {
      loadingCount++;
      textEl.textContent = message;
      overlay.classList.remove('hidden');
      this.setProgress(0);
    },

    hide() {
      loadingCount = Math.max(0, loadingCount - 1);
      if (loadingCount === 0) {
        overlay.classList.add('hidden');
      }
    },

    setProgress(percent, message) {
      currentProgress = Math.max(0, Math.min(100, percent));
      progressBar.style.width = currentProgress + '%';
      if (message) textEl.textContent = message;
    },

    setMessage(message) {
      textEl.textContent = message;
    },

    isVisible() {
      return !overlay.classList.contains('hidden');
    }
  };

  // Global fetch wrapper with loading
  const originalFetch = window.fetch;
  window.fetch = function(...args) {
    const url = args[0];
    // Don't show loading for API polls
    if (typeof url === 'string' && url.includes('/api/state')) {
      return originalFetch.apply(this, args);
    }
    Loading.show();
    return originalFetch.apply(this, args).finally(() => Loading.hide());
  };

  // Page load progress
  if (document.readyState === 'loading') {
    Loading.show('Hazırlanıyor...');
    let progress = 0;
    const interval = setInterval(() => {
      progress += Math.random() * 10;
      if (progress >= 90) progress = 90;
      Loading.setProgress(progress);
    }, 100);

    document.addEventListener('DOMContentLoaded', () => {
      clearInterval(interval);
      Loading.setProgress(100);
      setTimeout(() => Loading.hide(), 300);
    });
  }

  // Resource loading helper
  window.Loading.loadResources = async function(resources) {
    Loading.show('Kaynaklar yükleniyor...');
    const total = resources.length;
    let loaded = 0;

    for (const resource of resources) {
      try {
        if (resource.type === 'image') {
          await new Promise((resolve, reject) => {
            const img = new Image();
            img.onload = resolve;
            img.onerror = reject;
            img.src = resource.url;
          });
        } else if (resource.type === 'script') {
          await new Promise((resolve, reject) => {
            const script = document.createElement('script');
            script.onload = resolve;
            script.onerror = reject;
            script.src = resource.url;
            document.head.appendChild(script);
          });
        } else if (resource.type === 'style') {
          await new Promise((resolve, reject) => {
            const link = document.createElement('link');
            link.rel = 'stylesheet';
            link.onload = resolve;
            link.onerror = reject;
            link.href = resource.url;
            document.head.appendChild(link);
          });
        }
        loaded++;
        Loading.setProgress((loaded / total) * 100);
      } catch (e) {
        console.warn('Failed to load resource:', resource.url, e);
      }
    }

    Loading.setProgress(100);
    Loading.hide();
  };

  // Progress bar component
  window.Loading.createProgressBar = function(container, options = {}) {
    const bar = document.createElement('div');
    bar.className = 'pbar';
    bar.innerHTML = '<div class="pfill"></div>';
    container.appendChild(bar);
    
    const fill = bar.querySelector('.pfill');
    
    return {
      setProgress(percent) {
        fill.style.width = Math.max(0, Math.min(100, percent)) + '%';
      },
      setColor(color) {
        fill.style.background = color;
      },
      show() {
        bar.style.display = 'block';
      },
      hide() {
        bar.style.display = 'none';
      },
      remove() {
        bar.remove();
      }
    };
  };

  // Skeleton screen generator
  window.Loading.createSkeleton = function(type, count = 1) {
    const skeletons = [];
    for (let i = 0; i < count; i++) {
      let el;
      switch (type) {
        case 'card':
          el = document.createElement('div');
          el.className = 'panel card skeleton-stagger';
          el.innerHTML = `
            <div class="card-top">
              <div class="skeleton thumb skel-box"></div>
              <div class="row-main">
                <div class="skeleton skeleton-title"></div>
                <div class="skeleton skeleton-text w60"></div>
              </div>
            </div>
            <div class="skeleton skeleton-text"></div>
            <div class="skeleton skeleton-text w80"></div>
          `;
          break;
        case 'tile':
          el = document.createElement('div');
          el.className = 'tile skeleton-stagger';
          el.innerHTML = `
            <div class="skeleton tile-art"></div>
            <div class="skeleton tile-info">
              <div class="skeleton skeleton-text w60"></div>
              <div class="skeleton skeleton-text w40"></div>
            </div>
          `;
          break;
        case 'row':
          el = document.createElement('div');
          el.className = 'row skeleton-stagger';
          el.innerHTML = `
            <div class="skeleton thumb skel-box"></div>
            <div class="row-main">
              <div class="skeleton skeleton-text w60"></div>
              <div class="skeleton skeleton-text w40"></div>
            </div>
            <div class="skeleton skeleton-btn"></div>
          `;
          break;
        case 'list':
          el = document.createElement('div');
          el.className = 'list';
          for (let j = 0; j < count; j++) {
            const item = document.createElement('div');
            item.className = 'panel row skeleton-stagger';
            item.style.setProperty('--i', j);
            item.innerHTML = `
              <div class="skeleton thumb skel-box"></div>
              <div class="row-main">
                <div class="skeleton skeleton-text w60"></div>
                <div class="skeleton skeleton-text w40"></div>
              </div>
              <div class="skeleton skeleton-btn"></div>
            `;
            el.appendChild(item);
          }
          break;
        default:
          el = document.createElement('div');
          el.className = 'skeleton skeleton-stagger';
          el.style.setProperty('--i', i);
      }
      skeletons.push(el);
    }
    return skeletons;
  };
})();