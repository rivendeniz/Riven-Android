/**
 * AFK - Auto-fishing / Parkour Mini-game
 */

(function() {
  'use strict';

  const AFKGame = {
    canvas: null,
    ctx: null,
    running: false,
    animationId: null,
    lastTime: 0,
    
    // Game state
    player: { x: 0, y: 0, vx: 0, vy: 0, width: 30, height: 30, onGround: false },
    platforms: [],
    coins: [],
    particles: [],
    score: 0,
    cameraX: 0,
    cameraY: 0,
    keys: { left: false, right: false, up: false },
    
    // Constants
    GRAVITY: 0.5,
    JUMP_FORCE: -12,
    MOVE_SPEED: 5,
    MAX_SPEED: 8,
    FRICTION: 0.85,

    init(canvas) {
      this.canvas = canvas;
      this.ctx = canvas.getContext('2d');
      this.resize();
      this.generateLevel();
      this.bindEvents();
    },

    resize() {
      const rect = this.canvas.getBoundingClientRect();
      const dpr = window.devicePixelRatio || 1;
      this.canvas.width = rect.width * dpr;
      this.canvas.height = rect.height * dpr;
      this.ctx.scale(dpr, dpr);
      this.canvas.style.width = rect.width + 'px';
      this.canvas.style.height = rect.height + 'px';
      this.width = rect.width;
      this.height = rect.height;
    },

    generateLevel() {
      this.platforms = [];
      this.coins = [];
      
      // Ground
      this.platforms.push({ x: 0, y: this.height - 50, width: 5000, height: 50, type: 'ground' });
      
      // Platforms
      for (let i = 1; i < 50; i++) {
        const x = i * 100 + Math.random() * 50;
        const y = this.height - 150 - Math.random() * 200;
        const width = 80 + Math.random() * 100;
        this.platforms.push({ x, y, width, height: 20, type: 'platform' });
        
        // Coins on platforms
        if (Math.random() < 0.3) {
          this.coins.push({ x: x + width / 2, y: y - 40, collected: false, bob: Math.random() * Math.PI * 2 });
        }
      }
      
      // Reset player
      this.player.x = 100;
      this.player.y = this.height - 200;
      this.player.vx = 0;
      this.player.vy = 0;
      this.cameraX = 0;
      this.cameraY = 0;
      this.score = 0;
    },

    bindEvents() {
      // Keyboard
      const keydown = (e) => {
        if (e.code === 'ArrowLeft' || e.code === 'KeyA') this.keys.left = true;
        if (e.code === 'ArrowRight' || e.code === 'KeyD') this.keys.right = true;
        if (e.code === 'ArrowUp' || e.code === 'KeyW' || e.code === 'Space') { this.keys.up = true; e.preventDefault(); }
      };
      
      const keyup = (e) => {
        if (e.code === 'ArrowLeft' || e.code === 'KeyA') this.keys.left = false;
        if (e.code === 'ArrowRight' || e.code === 'KeyD') this.keys.right = false;
        if (e.code === 'ArrowUp' || e.code === 'KeyW' || e.code === 'Space') this.keys.up = false;
      };
      
      window.addEventListener('keydown', keydown);
      window.addEventListener('keyup', keyup);
      
      // Touch controls for mobile
      let touchStartX = 0;
      this.canvas.addEventListener('touchstart', (e) => {
        touchStartX = e.touches[0].clientX;
        const rect = this.canvas.getBoundingClientRect();
        const touchY = e.touches[0].clientY - rect.top;
        if (touchY < this.height / 2) this.keys.up = true;
      }, { passive: true });
      
      this.canvas.addEventListener('touchmove', (e) => {
        const deltaX = e.touches[0].clientX - touchStartX;
        this.keys.left = deltaX < -30;
        this.keys.right = deltaX > 30;
      }, { passive: true });
      
      this.canvas.addEventListener('touchend', () => {
        this.keys.left = false;
        this.keys.right = false;
        this.keys.up = false;
      });
      
      // Cleanup
      this._cleanup = () => {
        window.removeEventListener('keydown', keydown);
        window.removeEventListener('keyup', keyup);
      };
    },

    start() {
      if (this.running) return;
      this.running = true;
      this.lastTime = performance.now();
      this.loop(this.lastTime);
    },

    stop() {
      this.running = false;
      cancelAnimationFrame(this.animationId);
      if (this._cleanup) this._cleanup();
    },

    loop(time) {
      if (!this.running) return;
      
      const delta = (time - this.lastTime) / 16.67; // Normalize to 60fps
      this.lastTime = time;
      
      this.update(delta);
      this.render();
      
      this.animationId = requestAnimationFrame((t) => this.loop(t));
    },

    update(delta) {
      // Horizontal movement
      if (this.keys.left) this.player.vx -= this.MOVE_SPEED * 0.15 * delta;
      if (this.keys.right) this.player.vx += this.MOVE_SPEED * 0.15 * delta;
      
      // Clamp velocity
      this.player.vx = Math.max(-this.MAX_SPEED, Math.min(this.MAX_SPEED, this.player.vx));
      
      // Apply friction
      this.player.vx *= this.FRICTION;
      
      // Jump
      if (this.keys.up && this.player.onGround) {
        this.player.vy = this.JUMP_FORCE;
        this.player.onGround = false;
        this.createJumpParticles();
      }
      
      // Gravity
      this.player.vy += this.GRAVITY * delta;
      
      // Update position
      this.player.x += this.player.vx * delta;
      this.player.y += this.player.vy * delta;
      
      // Platform collision
      this.player.onGround = false;
      for (const platform of this.platforms) {
        if (this.checkCollision(this.player, platform)) {
          if (this.player.vy > 0 && this.player.y + this.player.height - this.player.vy * delta <= platform.y) {
            this.player.y = platform.y - this.player.height;
            this.player.vy = 0;
            this.player.onGround = true;
          }
        }
      }
      
      // World bounds
      if (this.player.y > this.height + 100) {
        this.player.y = this.height - 200;
        this.player.x = 100;
        this.player.vx = 0;
        this.player.vy = 0;
      }
      
      // Coin collection
      for (const coin of this.coins) {
        if (!coin.collected && this.checkCollision(this.player, { x: coin.x - 15, y: coin.y - 15, width: 30, height: 30 })) {
          coin.collected = true;
          this.score += 10;
          this.createCoinParticles(coin.x, coin.y);
        }
      }
      
      // Camera follow
      this.cameraX += (this.player.x - this.cameraX - this.width / 2) * 0.1;
      this.cameraY += (this.player.y - this.cameraY - this.height / 2) * 0.1;
      
      // Update coins bob
      for (const coin of this.coins) {
        coin.bob += 0.05 * delta;
      }
      
      // Update particles
      for (let i = this.particles.length - 1; i >= 0; i--) {
        const p = this.particles[i];
        p.x += p.vx * delta;
        p.y += p.vy * delta;
        p.vy += 0.2 * delta;
        p.life -= delta;
        if (p.life <= 0) this.particles.splice(i, 1);
      }
    },

    checkCollision(a, b) {
      return a.x < b.x + b.width &&
             a.x + a.width > b.x &&
             a.y < b.y + b.height &&
             a.y + a.height > b.y;
    },

    createJumpParticles() {
      for (let i = 0; i < 5; i++) {
        this.particles.push({
          x: this.player.x + this.player.width / 2,
          y: this.player.y + this.player.height,
          vx: (Math.random() - 0.5) * 5,
          vy: Math.random() * -5,
          size: Math.random() * 4 + 2,
          color: '#22c55e',
          life: 30
        });
      }
    },

    createCoinParticles(x, y) {
      for (let i = 0; i < 8; i++) {
        this.particles.push({
          x, y,
          vx: (Math.random() - 0.5) * 8,
          vy: Math.random() * -8,
          size: Math.random() * 6 + 3,
          color: '#f59e0b',
          life: 40
        });
      }
    },

    render() {
      const ctx = this.ctx;
      const w = this.width;
      const h = this.height;
      
      // Clear
      ctx.clearRect(0, 0, w, h);
      
      // Save and translate for camera
      ctx.save();
      ctx.translate(-this.cameraX, -this.cameraY);
      
      // Background gradient
      const grad = ctx.createLinearGradient(0, 0, 0, h);
      grad.addColorStop(0, '#0d1226');
      grad.addColorStop(1, '#141d33');
      ctx.fillStyle = grad;
      ctx.fillRect(this.cameraX, this.cameraY, w, h);
      
      // Platforms
      for (const platform of this.platforms) {
        if (platform.x + platform.width < this.cameraX - 50 || platform.x > this.cameraX + w + 50) continue;
        
        ctx.fillStyle = platform.type === 'ground' ? '#1e2d4a' : '#22d3ee44';
        ctx.fillRect(platform.x, platform.y, platform.width, platform.height);
        
        // Top highlight
        ctx.fillStyle = platform.type === 'ground' ? '#22d3ee33' : '#22d3ee66';
        ctx.fillRect(platform.x, platform.y, platform.width, 4);
      }
      
      // Coins
      for (const coin of this.coins) {
        if (coin.collected) continue;
        if (coin.x < this.cameraX - 50 || coin.x > this.cameraX + w + 50) continue;
        
        const bobY = Math.sin(coin.bob) * 5;
        ctx.save();
        ctx.translate(coin.x, coin.y + bobY);
        ctx.rotate(coin.bob * 0.5);
        
        // Coin glow
        const glow = ctx.createRadialGradient(0, 0, 0, 0, 0, 20);
        glow.addColorStop(0, '#f59e0b88');
        glow.addColorStop(1, '#f59e0b00');
        ctx.fillStyle = glow;
        ctx.beginPath();
        ctx.arc(0, 0, 20, 0, Math.PI * 2);
        ctx.fill();
        
        // Coin body
        ctx.fillStyle = '#f59e0b';
        ctx.beginPath();
        ctx.arc(0, 0, 12, 0, Math.PI * 2);
        ctx.fill();
        
        ctx.fillStyle = '#fbbf24';
        ctx.beginPath();
        ctx.arc(0, 0, 8, 0, Math.PI * 2);
        ctx.fill();
        
        ctx.restore();
      }
      
      // Player
      ctx.fillStyle = '#22d3ee';
      ctx.fillRect(this.player.x, this.player.y, this.player.width, this.player.height);
      
      // Player eyes
      ctx.fillStyle = '#0d1226';
      const eyeY = this.player.y + 8;
      ctx.fillRect(this.player.x + 6, eyeY, 6, 6);
      ctx.fillRect(this.player.x + 18, eyeY, 6, 6);
      
      // Particles
      for (const p of this.particles) {
        ctx.globalAlpha = Math.max(0, p.life / 40);
        ctx.fillStyle = p.color;
        ctx.beginPath();
        ctx.arc(p.x, p.y, p.size, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.globalAlpha = 1;
      
      ctx.restore();
      
      // UI - Score
      ctx.fillStyle = '#e8eefc';
      ctx.font = 'bold 24px system-ui';
      ctx.textAlign = 'left';
      ctx.fillText('Skor: ' + this.score, 20, 40);
      
      // Controls hint
      ctx.font = '14px system-ui';
      ctx.fillStyle = '#94a3b8';
      ctx.fillText('← → hareket, ↑/SPACE zıplama', 20, h - 20);
    },

    page() {
      const container = h('div', { class: 'afk-container' },
        h('canvas', { id: 'afk-canvas', style: 'width:100%;height:100%;display:block' })
      );
      
      // Initialize after DOM insertion
      setTimeout(() => {
        const canvas = document.getElementById('afk-canvas');
        if (canvas) this.init(canvas);
      }, 0);
      
      return container;
    }
  };

  window.AFKGame = AFKGame;
})();