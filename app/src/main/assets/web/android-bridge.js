/**
 * Android Bridge - Communication between WebView and native Android
 * This replaces the local HTTP server API calls with direct native calls
 */

(function() {
  'use strict';

  // Check if running in Android WebView
  const isAndroid = typeof RivenAndroid !== 'undefined';
  
  // Queue for pending API calls
  const pendingCalls = new Map();
  let callId = 0;

  // Android interface wrapper
  const Android = {
    // Show toast message
    toast(message, type = 'ok') {
      if (isAndroid) {
        RivenAndroid.showToast(message);
      } else {
        // Fallback for browser testing
        console.log('[Toast]', type, message);
      }
    },

    // Launch Minecraft instance
    launchInstance(instanceId, repair = false, server = '') {
      if (isAndroid) {
        RivenAndroid.launchInstance(instanceId, repair, server);
      } else {
        console.log('[Launch]', instanceId, repair, server);
      }
    },

    // Open folder
    openFolder(path) {
      if (isAndroid) {
        RivenAndroid.openFolder(path);
      } else {
        console.log('[OpenFolder]', path);
      }
    },

    // Open external URL
    openUrl(url) {
      if (isAndroid) {
        RivenAndroid.openUrl(url);
      } else {
        window.open(url, '_blank');
      }
    },

    // Get account info
    getAccountInfo() {
      if (isAndroid) {
        try {
          return JSON.parse(RivenAndroid.getAccountInfo());
        } catch (e) {
          return null;
        }
      }
      return null;
    },

    // Minimize app
    minimize() {
      if (isAndroid) {
        RivenAndroid.minimizeApp();
      }
    },

    // Close app
    close() {
      if (isAndroid) {
        RivenAndroid.closeApp();
      }
    },

    // Vibrate
    vibrate(pattern = '50') {
      if (isAndroid) {
        RivenAndroid.vibrate(pattern);
      }
    },

    // Generic API call to native
    async api(path, options = {}) {
      if (!isAndroid) {
        // Fallback to HTTP API for browser testing
        return this.httpApi(path, options);
      }

      return new Promise((resolve, reject) => {
        const id = ++callId;
        const timeout = setTimeout(() => {
          pendingCalls.delete(id);
          reject(new Error('API call timeout'));
        }, 30000);

        pendingCalls.set(id, { resolve, reject, timeout });

        // For now, we'll use the HTTP server approach
        // In a full implementation, we'd add a native API method
        this.httpApi(path, options).then(resolve).catch(reject);
      });
    },

    // HTTP API fallback (uses local server)
    async httpApi(path, options = {}) {
      const token = document.querySelector('meta[name="riven-token"]')?.content || '';
      const url = '/api' + path;
      
      const response = await fetch(url, {
        method: options.method || 'GET',
        headers: {
          'X-Riven-Token': token,
          'Content-Type': 'application/json',
        },
        body: options.body ? JSON.stringify(options.body) : undefined,
        keepalive: !!options.keepalive,
      });

      let data = {};
      try {
        data = await response.json();
      } catch (_) {}

      if (!response.ok) {
        throw new Error(data.error || 'Error ' + response.status);
      }
      return data;
    },

    // Handle auth callback from native
    handleAuthCallback(data) {
      // This will be called from native after Microsoft auth
      window.dispatchEvent(new CustomEvent('riven-auth-callback', { detail: data }));
    }
  };

  // Expose globally
  window.RivenAndroid = Android;

  // Override the api function in app.js to use Android bridge
  // This is done after app.js loads
  document.addEventListener('DOMContentLoaded', () => {
    // Wait for app.js to define api function
    const checkApi = setInterval(() => {
      if (window.api && window.api !== Android.httpApi) {
        clearInterval(checkApi);
        // Store original
        window._originalApi = window.api;
        // Override with Android bridge
        window.api = Android.api.bind(Android);
      }
    }, 100);
  });

  // Handle deep links from native
  window.handleDeepLink = function(url) {
    const parsed = new URL(url, 'riven://');
    const action = parsed.hostname;
    const params = Object.fromEntries(parsed.searchParams);
    
    switch (action) {
      case 'launch':
        if (params.instance) {
          Android.launchInstance(params.instance, params.repair === 'true', params.server || '');
        }
        break;
      case 'auth':
        Android.handleAuthCallback(params);
        break;
      case 'folder':
        if (params.path) {
          Android.openFolder(params.path);
        }
        break;
    }
  };

  // Handle native callbacks
  window.nativeCallback = function(callbackId, result) {
    const pending = pendingCalls.get(parseInt(callbackId));
    if (pending) {
      clearTimeout(pending.timeout);
      pendingCalls.delete(parseInt(callbackId));
      if (result.error) {
        pending.reject(new Error(result.error));
      } else {
        pending.resolve(result.data);
      }
    }
  };

  // Notify native that WebView is ready
  if (isAndroid) {
    document.addEventListener('DOMContentLoaded', () => {
      // WebView is ready
      console.log('Riven WebView ready');
    });
  }
})();