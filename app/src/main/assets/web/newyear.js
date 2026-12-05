/**
 * NewYear - Seasonal Decorations (Year 1)
 */

(function() {
  'use strict';

  const decorations = document.createElement('div');
  decorations.className = 'ny-decorations';
  document.body.appendChild(decorations);

  let snowflakes = [];
  let animationId = null;
  let lastTime = 0;
  let enabled = false;

  // Check if it's holiday season (December)
  function isHolidaySeason() {
    const month = new Date().getMonth();
    return month === 11; // December
  }

  // Snowflake class
  class Snowflake {
    constructor() {
      this.reset();
    }

    reset() {
      this.x = Math.random() * window.innerWidth;
      this.y = -20;
      this.size = Math.random() * 8 + 4;
      this.speedY = Math.random() * 1.5 + 0.5;
      this.speedX = (Math.random() - 0.5) * 1;
      this.opacity = Math.random() * 0.6 + 0.3;
      this.rotation = Math.random() * Math.PI * 2;
      this.rotationSpeed = (Math.random() - 0.5) * 0.02;
      this.wobble = Math.random() * Math.PI * 2;
      this.wobbleSpeed = (Math.random() - 0.5) * 0.01;
    }

    update(delta) {
      this.y += this.speedY * delta;
      this.x += this.speedX * delta + Math.sin(this.wobble) * 0.5 * delta;
      this.wobble += this.wobbleSpeed * delta;
      this.rotation += this.rotationSpeed * delta;

      if (this.y > window.innerHeight + 20 || this.x < -20 || this.x > window.innerWidth + 20) {
        this.reset();
        this.y = -20;
      }
    }

    draw(ctx) {
      ctx.save();
      ctx.translate(this.x, this.y);
      ctx.rotate(this.rotation);
      ctx.globalAlpha = this.opacity;
      ctx.fillStyle = '#ffffff';
      ctx.beginPath();
      // Draw snowflake shape
      for (let i = 0; i < 6; i++) {
        const angle = (i / 6) * Math.PI * 2;
        ctx.moveTo(0, 0);
        ctx.lineTo(Math.cos(angle) * this.size, Math.sin(angle) * this.size);
      }
      ctx.stroke();
      ctx.restore();
    }
  }

  function createSnowflakes(count) {
    snowflakes = [];
    for (let i = 0; i < count; i++) {
      snowflakes.push(new Snowflake());
    }
  }

  function animate(time) {
    if (!enabled) return;
    
    const delta = (time - lastTime) / 16.67; // Normalize to 60fps
    lastTime = time;

    const ctx = decorations.getContext('2d');
    if (!ctx) return;

    // Resize canvas
    if (decorations.width !== window.innerWidth || decorations.height !== window.innerHeight) {
      decorations.width = window.innerWidth;
      decorations.height = window.innerHeight;
    }

    ctx.clearRect(0, 0, window.innerWidth, window.innerHeight);

    for (const flake of snowflakes) {
      flake.update(delta);
      flake.draw(ctx);
    }

    animationId = requestAnimationFrame(animate);
  }

  function start() {
    if (enabled) return;
    if (!isHolidaySeason()) return;
    
    enabled = true;
    createSnowflakes(Math.min(100, Math.floor(window.innerWidth * window.innerHeight / 10000)));
    lastTime = performance.now();
    animate(lastTime);
  }

  function stop() {
    enabled = false;
    cancelAnimationFrame(animationId);
    const ctx = decorations.getContext('2d');
    if (ctx) ctx.clearRect(0, 0, window.innerWidth, window.innerHeight);
  }

  // Handle resize
  window.addEventListener('resize', () => {
    if (enabled) {
      createSnowflakes(Math.min(100, Math.floor(window.innerWidth * window.innerHeight / 10000)));
    }
  });

  // Reduced motion
  const mediaQuery = window.matchMedia('(prefers-reduced-motion: reduce)');
  mediaQuery.addEventListener('change', (e) => {
    if (e.matches) stop();
    else if (isHolidaySeason()) start();
  });

  // Start if holiday season
  if (isHolidaySeason() && !mediaQuery.matches) {
    // Delay start to not block initial load
    setTimeout(start, 2000);
  }

  window.NewYear = { start, stop };
})();