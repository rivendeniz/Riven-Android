/**
 * Liquid2 - Additional Particle Effects
 * Adds floating particles and ambient effects
 */

(function() {
  'use strict';

  const canvas = document.getElementById('scene');
  if (!canvas) return;

  // Create a separate canvas for particles
  const particleCanvas = document.createElement('canvas');
  particleCanvas.style.position = 'absolute';
  particleCanvas.style.top = '0';
  particleCanvas.style.left = '0';
  particleCanvas.style.width = '100%';
  particleCanvas.style.height = '100%';
  particleCanvas.style.pointerEvents = 'none';
  particleCanvas.style.zIndex = '1';
  canvas.parentNode.insertBefore(particleCanvas, canvas.nextSibling);

  const ctx = particleCanvas.getContext('2d');
  let width = 0, height = 0;
  let particles = [];
  let animationId = null;
  let time = 0;

  const COLORS = [
    'rgba(34, 211, 238, 0.4)',
    'rgba(59, 130, 246, 0.3)',
    'rgba(168, 85, 247, 0.3)',
    'rgba(236, 72, 153, 0.3)',
    'rgba(245, 158, 11, 0.3)',
    'rgba(34, 197, 94, 0.3)',
  ];

  class Particle {
    constructor() {
      this.reset();
    }

    reset() {
      this.x = Math.random() * width;
      this.y = height + Math.random() * 100;
      this.size = Math.random() * 3 + 1;
      this.speedY = -(Math.random() * 0.5 + 0.2);
      this.speedX = (Math.random() - 0.5) * 0.3;
      this.opacity = Math.random() * 0.5 + 0.1;
      this.color = COLORS[Math.floor(Math.random() * COLORS.length)];
      this.life = 0;
      this.maxLife = Math.random() * 200 + 100;
      this.wobble = Math.random() * Math.PI * 2;
      this.wobbleSpeed = (Math.random() - 0.5) * 0.05;
    }

    update() {
      this.y += this.speedY;
      this.x += this.speedX + Math.sin(this.wobble) * 0.2;
      this.wobble += this.wobbleSpeed;
      this.life++;
      
      if (this.y < -this.size || this.life > this.maxLife) {
        this.reset();
        this.y = height + this.size;
      }
    }

    draw() {
      ctx.save();
      ctx.globalAlpha = this.opacity * (1 - this.life / this.maxLife);
      ctx.fillStyle = this.color;
      ctx.beginPath();
      ctx.arc(this.x, this.y, this.size, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }
  }

  function resize() {
    const dpr = window.devicePixelRatio || 1;
    width = particleCanvas.clientWidth * dpr;
    height = particleCanvas.clientHeight * dpr;
    if (particleCanvas.width !== width || particleCanvas.height !== height) {
      particleCanvas.width = width;
      particleCanvas.height = height;
    }
  }

  function init() {
    resize();
    const count = Math.min(50, Math.floor((width * height) / 150000));
    particles = [];
    for (let i = 0; i < count; i++) {
      particles.push(new Particle());
    }
  }

  function animate(timestamp) {
    time = timestamp * 0.001;
    
    ctx.clearRect(0, 0, width, height);
    
    for (const p of particles) {
      p.update();
      p.draw();
    }
    
    animationId = requestAnimationFrame(animate);
  }

  // Handle theme changes
  const observer = new MutationObserver(() => {
    // Colors will update on next frame
  });
  observer.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });

  // Handle resize
  let resizeTimeout;
  window.addEventListener('resize', () => {
    clearTimeout(resizeTimeout);
    resizeTimeout = setTimeout(init, 100);
  });

  // Visibility
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) {
      cancelAnimationFrame(animationId);
    } else {
      animate(0);
    }
  });

  // Start
  init();
  animate(0);

  // Expose
  window.LiquidParticles = {
    pause: () => cancelAnimationFrame(animationId),
    resume: () => animate(0),
    setCount: (count) => {
      particles = [];
      for (let i = 0; i < Math.min(count, 100); i++) {
        particles.push(new Particle());
      }
    }
  };
})();