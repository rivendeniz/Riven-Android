/**
 * BGFX - Background Effects Manager
 * Manages all background visual effects
 */

(function() {
  'use strict';

  const effects = {
    liquid: null,
    particles: null,
    newyear: null,
    newyear2: null
  };

  let currentQuality = 'high'; // 'high', 'medium', 'low'
  let isVisible = true;

  // Quality presets
  const qualityPresets = {
    high: {
      liquid: true,
      particles: true,
      maxParticles: 50,
      shaderComplexity: 'full'
    },
    medium: {
      liquid: true,
      particles: true,
      maxParticles: 30,
      shaderComplexity: 'reduced'
    },
    low: {
      liquid: false,
      particles: false,
      maxParticles: 0,
      shaderComplexity: 'minimal'
    }
  };

  // Initialize effects
  function init() {
    // Wait for liquid.js and liquid2.js to load
    if (window.LiquidBg) {
      effects.liquid = window.LiquidBg;
    }
    if (window.LiquidParticles) {
      effects.particles = window.LiquidParticles;
    }
    if (window.NewYear) {
      effects.newyear = window.NewYear;
    }
    if (window.NewYear2) {
      effects.newyear2 = window.NewYear2;
    }

    // Load saved quality
    const saved = localStorage.getItem('riven_bg_quality');
    if (saved) setQuality(saved);

    // Handle visibility
    document.addEventListener('visibilitychange', () => {
      isVisible = !document.hidden;
      if (isVisible) resume();
      else pause();
    });

    // Handle performance
    if ('requestIdleCallback' in window) {
      requestIdleCallback(() => {
        checkPerformance();
      });
    }

    // Expose API
    window.BGFX = {
      setQuality,
      getQuality: () => currentQuality,
      pause,
      resume,
      toggleEffect: (name, enabled) => toggleEffect(name, enabled),
      isEffectEnabled: (name) => isEffectEnabled(name)
    };
  }

  function setQuality(quality) {
    if (!qualityPresets[quality]) quality = 'high';
    currentQuality = quality;
    localStorage.setItem('riven_bg_quality', quality);
    
    const preset = qualityPresets[quality];
    
    // Apply to liquid
    if (effects.liquid) {
      if (preset.liquid) effects.liquid.resume();
      else effects.liquid.pause();
    }
    
    // Apply to particles
    if (effects.particles) {
      if (preset.particles) {
        effects.particles.resume();
        effects.particles.setCount(preset.maxParticles);
      } else {
        effects.particles.pause();
      }
    }
  }

  function toggleEffect(name, enabled) {
    switch (name) {
      case 'liquid':
        if (effects.liquid) enabled ? effects.liquid.resume() : effects.liquid.pause();
        break;
      case 'particles':
        if (effects.particles) enabled ? effects.particles.resume() : effects.particles.pause();
        break;
      case 'newyear':
        if (effects.newyear) enabled ? effects.newyear.start() : effects.newyear.stop();
        break;
      case 'newyear2':
        if (effects.newyear2) enabled ? effects.newyear2.start() : effects.newyear2.stop();
        break;
    }
  }

  function isEffectEnabled(name) {
    switch (name) {
      case 'liquid':
        return effects.liquid && currentQuality !== 'low';
      case 'particles':
        return effects.particles && currentQuality !== 'low';
      default:
        return false;
    }
  }

  function pause() {
    if (effects.liquid) effects.liquid.pause();
    if (effects.particles) effects.particles.pause();
    if (effects.newyear) effects.newyear.stop();
    if (effects.newyear2) effects.newyear2.stop();
  }

  function resume() {
    const preset = qualityPresets[currentQuality];
    if (preset.liquid && effects.liquid) effects.liquid.resume();
    if (preset.particles && effects.particles) effects.particles.resume();
    // Seasonal effects auto-start based on date
  }

  function checkPerformance() {
    // Simple FPS check
    let frames = 0;
    let lastTime = performance.now();
    
    function countFrames(now) {
      frames++;
      if (now - lastTime >= 1000) {
        const fps = frames;
        frames = 0;
        lastTime = now;
        
        // Auto-reduce quality if FPS is low
        if (fps < 30 && currentQuality !== 'low') {
          setQuality(currentQuality === 'high' ? 'medium' : 'low');
        } else if (fps > 55 && currentQuality !== 'high') {
          // Could auto-increase but let's not to save battery
        }
      }
      requestAnimationFrame(countFrames);
    }
    
    requestAnimationFrame(countFrames);
  }

  // Battery status
  if ('getBattery' in navigator) {
    navigator.getBattery().then(battery => {
      battery.addEventListener('levelchange', () => {
        if (battery.level < 0.2 && currentQuality !== 'low') {
          setQuality('low');
        }
      });
    });
  }

  // Initialize when DOM ready
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();