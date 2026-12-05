/**
 * Extras - Utility functions and polyfills for Riven Launcher
 */

(function() {
  'use strict';

  // Polyfills
  if (!Element.prototype.closest) {
    Element.prototype.closest = function(s) {
      let el = this;
      do {
        if (el.matches(s)) return el;
        el = el.parentElement || el.parentNode;
      } while (el !== null && el.nodeType === 1);
      return null;
    };
  }

  if (!NodeList.prototype.forEach) {
    NodeList.prototype.forEach = Array.prototype.forEach;
  }

  if (!HTMLFormElement.prototype.reportValidity) {
    HTMLFormElement.prototype.reportValidity = function() {
      return this.checkValidity();
    };
  }

  // Utility functions
  const Utils = {
    // DOM helpers
    $(selector, root = document) {
      return root.querySelector(selector);
    },

    $$(selector, root = document) {
      return Array.from(root.querySelectorAll(selector));
    },

    // Create element with attributes and children
    h(tag, props = {}, ...children) {
      const el = document.createElement(tag);
      for (const [k, v] of Object.entries(props)) {
        if (k === 'class') el.className = v;
        else if (k === 'style') el.style.cssText = v;
        else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
        else if (v === true) el.setAttribute(k, '');
        else if (v !== false && v != null) el.setAttribute(k, k === 'title' || k === 'placeholder' ? i18n.tr(String(v)) : v);
      }
      for (const child of children.flat(Infinity)) {
        if (child == null || child === false) continue;
        el.append(child.nodeType ? child : document.createTextNode(i18n.tr(String(child))));
      }
      return el;
    },

    // Event delegation
    delegate(parent, selector, event, handler) {
      parent.addEventListener(event, e => {
        const target = e.target.closest(selector);
        if (target) handler.call(target, e);
      });
    },

    // Debounce
    debounce(fn, delay) {
      let timeoutId;
      return (...args) => {
        clearTimeout(timeoutId);
        timeoutId = setTimeout(() => fn(...args), delay);
      };
    },

    // Throttle
    throttle(fn, limit) {
      let inThrottle;
      return (...args) => {
        if (!inThrottle) {
          fn(...args);
          inThrottle = true;
          setTimeout(() => inThrottle = false, limit);
        }
      };
    },

    // Format number
    fmtNum(n) {
      if (n >= 1e6) return (n / 1e6).toFixed(1) + 'M';
      if (n >= 1e3) return (n / 1e3).toFixed(1) + 'K';
      return String(n);
    },

    // Format bytes
    fmtBytes(bytes) {
      if (bytes >= 1073741824) return (bytes / 1073741824).toFixed(2) + ' GB';
      if (bytes >= 1048576) return (bytes / 1048576).toFixed(1) + ' MB';
      if (bytes >= 1024) return (bytes / 1024).toFixed(1) + ' KB';
      return bytes + ' B';
    },

    // Format time ago
    timeAgo(ts) {
      if (!ts) return i18n.tr('time.never');
      const diff = Math.max(0, Date.now() / 1000 - ts);
      if (diff < 90) return i18n.tr('time.just_now');
      if (diff < 3600) return i18n.tr('time.minutes_ago', { count: Math.round(diff / 60) });
      if (diff < 86400) return i18n.tr('time.hours_ago', { count: Math.round(diff / 3600) });
      return i18n.tr('time.days_ago', { count: Math.round(diff / 86400) });
    },

    // Capitalize
    capitalize(str) {
      return String(str).charAt(0).toUpperCase() + String(str).slice(1);
    },

    // Hash color
    hashColor(str) {
      let hash = 0;
      for (let i = 0; i < String(str).length; i++) {
        hash = str.charCodeAt(i) + ((hash << 5) - hash);
      }
      return Math.abs(hash) % 8;
    },

    // Gradient CSS variables
    cvars(index) {
      const colors = [
        ['#facc15', '#f59e0b'],
        ['#60a5fa', '#2563eb'],
        ['#f472b6', '#a855f7'],
        ['#fb7185', '#e11d48'],
        ['#34d399', '#059669'],
        ['#a78bfa', '#6d28d9'],
        ['#fb923c', '#ea580c'],
        ['#22d3ee', '#0891b2'],
      ];
      const [c1, c2] = colors[index % 8];
      return `--c1:${c1};--c2:${c2}`;
    },

    // Gradient string
    grad(index) {
      const colors = [
        ['#facc15', '#f59e0b'],
        ['#60a5fa', '#2563eb'],
        ['#f472b6', '#a855f7'],
        ['#fb7185', '#e11d48'],
        ['#34d399', '#059669'],
        ['#a78bfa', '#6d28d9'],
        ['#fb923c', '#ea580c'],
        ['#22d3ee', '#0891b2'],
      ];
      const [c1, c2] = colors[index % 8];
      return `linear-gradient(135deg, ${c1}, ${c2})`;
    },

    // Deep clone
    deepClone(obj) {
      return JSON.parse(JSON.stringify(obj));
    },

    // Debounced localStorage
    storage: {
      get(key, defaultValue) {
        try {
          const item = localStorage.getItem(key);
          return item ? JSON.parse(item) : defaultValue;
        } catch {
          return defaultValue;
        }
      },
      set(key, value) {
        try {
          localStorage.setItem(key, JSON.stringify(value));
        } catch (e) {
          console.warn('localStorage set failed:', e);
        }
      },
      remove(key) {
        try {
          localStorage.removeItem(key);
        } catch (e) {
          console.warn('localStorage remove failed:', e);
        }
      }
    },

    // Query string
    parseQuery(str) {
      return Object.fromEntries(new URLSearchParams(str));
    },

    stringifyQuery(obj) {
      return new URLSearchParams(obj).toString();
    },

    // Copy to clipboard
    async copyToClipboard(text) {
      try {
        await navigator.clipboard.writeText(text);
        return true;
      } catch {
        // Fallback
        const textarea = document.createElement('textarea');
        textarea.value = text;
        textarea.style.position = 'fixed';
        textarea.style.opacity = '0';
        document.body.appendChild(textarea);
        textarea.select();
        try {
          document.execCommand('copy');
          document.body.removeChild(textarea);
          return true;
        } catch {
          document.body.removeChild(textarea);
          return false;
        }
      }
    },

    // Download file
    downloadFile(data, filename, type = 'application/octet-stream') {
      const blob = typeof data === 'string' ? new Blob([data], { type }) : data;
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = filename;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
    },

    // Open external URL
    openExternal(url) {
      window.open(url, '_blank', 'noopener,noreferrer');
    },

    // Generate ID
    generateId(length = 10) {
      const chars = 'abcdef0123456789';
      let result = '';
      for (let i = 0; i < length; i++) {
        result += chars[Math.floor(Math.random() * chars.length)];
      }
      return result;
    },

    // Color contrast
    getContrastColor(hex) {
      const r = parseInt(hex.slice(1, 3), 16);
      const g = parseInt(hex.slice(3, 5), 16);
      const b = parseInt(hex.slice(5, 7), 16);
      const luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255;
      return luminance > 0.5 ? '#0d1226' : '#e8eefc';
    },

    // Lerp
    lerp(a, b, t) {
      return a + (b - a) * t;
    },

    // Clamp
    clamp(val, min, max) {
      return Math.max(min, Math.min(max, val));
    },

    // Random range
    random(min, max) {
      return Math.random() * (max - min) + min;
    },

    // Random int
    randomInt(min, max) {
      return Math.floor(Math.random() * (max - min + 1)) + min;
    },

    // Sleep
    sleep(ms) {
      return new Promise(resolve => setTimeout(resolve, ms));
    },

    // Retry with backoff
    async retry(fn, retries = 3, baseDelay = 1000) {
      for (let i = 0; i < retries; i++) {
        try {
          return await fn();
        } catch (e) {
          if (i === retries - 1) throw e;
          await this.sleep(baseDelay * Math.pow(2, i));
        }
      }
    },

    // Class toggle helpers
    toggleClass(el, className, force) {
      if (force !== undefined) {
        el.classList.toggle(className, force);
      } else {
        el.classList.toggle(className);
      }
      return el.classList.contains(className);
    },

    addClass(el, ...classes) {
      el.classList.add(...classes);
    },

    removeClass(el, ...classes) {
      el.classList.remove(...classes);
    },

    hasClass(el, className) {
      return el.classList.contains(className);
    },

    // Style helpers
    setStyle(el, styles) {
      Object.assign(el.style, styles);
    },

    getStyle(el, prop) {
      return getComputedStyle(el).getPropertyValue(prop);
    },

    // Animation helpers
    animate(el, keyframes, options) {
      return el.animate(keyframes, options);
    },

    fadeIn(el, duration = 200) {
      el.style.opacity = '0';
      el.style.display = '';
      return new Promise(resolve => {
        requestAnimationFrame(() => {
          el.style.transition = `opacity ${duration}ms ease-out`;
          el.style.opacity = '1';
          setTimeout(resolve, duration);
        });
      });
    },

    fadeOut(el, duration = 200) {
      el.style.transition = `opacity ${duration}ms ease-out`;
      el.style.opacity = '0';
      return new Promise(resolve => {
        setTimeout(() => {
          el.style.display = 'none';
          resolve();
        }, duration);
      });
    },

    slideDown(el, duration = 200) {
      el.style.height = 'auto';
      const height = el.scrollHeight + 'px';
      el.style.height = '0';
      el.style.overflow = 'hidden';
      el.style.display = '';
      return new Promise(resolve => {
        requestAnimationFrame(() => {
          el.style.transition = `height ${duration}ms ease-out`;
          el.style.height = height;
          setTimeout(() => {
            el.style.height = 'auto';
            el.style.overflow = '';
            el.style.transition = '';
            resolve();
          }, duration);
        });
      });
    },

    slideUp(el, duration = 200) {
      el.style.height = el.scrollHeight + 'px';
      el.style.overflow = 'hidden';
      return new Promise(resolve => {
        requestAnimationFrame(() => {
          el.style.transition = `height ${duration}ms ease-out`;
          el.style.height = '0';
          setTimeout(() => {
            el.style.display = 'none';
            el.style.height = '';
            el.style.overflow = '';
            el.style.transition = '';
            resolve();
          }, duration);
        });
      });
    },

    // Form helpers
    serializeForm(form) {
      const data = {};
      new FormData(form).forEach((value, key) => {
        if (data[key]) {
          if (!Array.isArray(data[key])) data[key] = [data[key]];
          data[key].push(value);
        } else {
          data[key] = value;
        }
      });
      return data;
    },

    fillForm(form, data) {
      for (const [key, value] of Object.entries(data)) {
        const input = form.elements.namedItem(key);
        if (input) {
          if (input.type === 'checkbox') {
            input.checked = !!value;
          } else if (input.type === 'radio') {
            const radio = form.querySelector(`[name="${key}"][value="${value}"]`);
            if (radio) radio.checked = true;
          } else {
            input.value = value;
          }
        }
      }
    },

    // Validation
    validateEmail(email) {
      return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
    },

    validateUrl(url) {
      try {
        new URL(url);
        return true;
      } catch {
        return false;
      }
    },

    validateMinecraftName(name) {
      return /^[a-zA-Z0-9_]{3,16}$/.test(name);
    },

    // Image helpers
    loadImage(src) {
      return new Promise((resolve, reject) => {
        const img = new Image();
        img.onload = () => resolve(img);
        img.onerror = reject;
        img.src = src;
      });
    },

    resizeImage(file, maxWidth = 256, maxHeight = 256, quality = 0.9) {
      return new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = e => {
          const img = new Image();
          img.onload = () => {
            const canvas = document.createElement('canvas');
            let { width, height } = img;
            
            if (width > maxWidth || height > maxHeight) {
              const ratio = Math.min(maxWidth / width, maxHeight / height);
              width *= ratio;
              height *= ratio;
            }
            
            canvas.width = width;
            canvas.height = height;
            const ctx = canvas.getContext('2d');
            ctx.drawImage(img, 0, 0, width, height);
            canvas.toBlob(blob => resolve(blob), 'image/png', quality);
          };
          img.onerror = reject;
          img.src = e.target.result;
        };
        reader.onerror = reject;
        reader.readAsDataURL(file);
      });
    },

    // Device detection
    isMobile() {
      return /Android|webOS|iPhone|iPad|iPod|BlackBerry|IEMobile|Opera Mini/i.test(navigator.userAgent) ||
             (navigator.maxTouchPoints > 1 && window.innerWidth <= 760);
    },

    isAndroid() {
      return /Android/i.test(navigator.userAgent);
    },

    isIOS() {
      return /iPhone|iPad|iPod/i.test(navigator.userAgent);
    },

    isTouch() {
      return 'ontouchstart' in window || navigator.maxTouchPoints > 0;
    },

    // Network status
    isOnline() {
      return navigator.onLine;
    },

    onOnline(callback) {
      window.addEventListener('online', callback);
      return () => window.removeEventListener('online', callback);
    },

    onOffline(callback) {
      window.addEventListener('offline', callback);
      return () => window.removeEventListener('offline', callback);
    },

    // Visibility
    onVisibilityChange(callback) {
      document.addEventListener('visibilitychange', callback);
      return () => document.removeEventListener('visibilitychange', callback);
    },

    // Fullscreen
    async requestFullscreen(el = document.documentElement) {
      try {
        await el.requestFullscreen();
        return true;
      } catch {
        return false;
      }
    },

    async exitFullscreen() {
      try {
        await document.exitFullscreen();
        return true;
      } catch {
        return false;
      }
    },

    isFullscreen() {
      return document.fullscreenElement !== null;
    },

    // Wake lock
    async requestWakeLock() {
      if ('wakeLock' in navigator) {
        try {
          return await navigator.wakeLock.request('screen');
        } catch {
          return null;
        }
      }
      return null;
    }
  };

  // Export
  window.Utils = Utils;
  window.$ = Utils.$;
  window.$$ = Utils.$$;
  window.h = Utils.h;

  // Global error handler
  window.addEventListener('error', e => {
    console.error('Global error:', e.error || e.message);
  });

  window.addEventListener('unhandledrejection', e => {
    console.error('Unhandled rejection:', e.reason);
  });

  // Performance monitoring
  if ('performance' in window) {
    window.addEventListener('load', () => {
      setTimeout(() => {
        const perf = performance.getEntriesByType('navigation')[0];
        if (perf) {
          console.log(`Page load: ${perf.loadEventEnd - perf.startTime}ms`);
        }
      }, 0);
    });
  }
})();