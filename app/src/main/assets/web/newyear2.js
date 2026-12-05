/**
 * NewYear2 - Additional Seasonal Effects (Year 2+)
 */

(function() {
  'use strict';

  let enabled = false;
  let elements = [];
  let animationId = null;

  function isHolidaySeason() {
    const month = new Date().getMonth();
    return month === 11; // December
  }

  function createElements() {
    // Clear existing
    elements.forEach(el => el.remove());
    elements = [];

    // Countdown
    const countdown = document.createElement('div');
    countdown.className = 'ny-countdown';
    countdown.innerHTML = `
      <div class="ny-countdown-item">
        <div class="ny-countdown-value" id="ny-days">00</div>
        <div class="ny-countdown-label">Gün</div>
      </div>
      <div class="ny-countdown-item">
        <div class="ny-countdown-value" id="ny-hours">00</div>
        <div class="ny-countdown-label">Saat</div>
      </div>
      <div class="ny-countdown-item">
        <div class="ny-countdown-value" id="ny-mins">00</div>
        <div class="ny-countdown-label">Dakika</div>
      </div>
      <div class="ny-countdown-item">
        <div class="ny-countdown-value" id="ny-secs">00</div>
        <div class="ny-countdown-label">Saniye</div>
      </div>
    `;
    document.body.appendChild(countdown);
    elements.push(countdown);

    // Tree
    const tree = document.createElement('div');
    tree.className = 'ny-tree';
    tree.innerHTML = `
      <svg viewBox="0 0 100 140" fill="none" xmlns="http://www.w3.org/2000/svg">
        <path d="M50 0 L95 50 L5 50 Z" fill="#22c55e"/>
        <path d="M50 20 L90 80 L10 80 Z" fill="#16a34a"/>
        <path d="M50 40 L85 110 L15 110 Z" fill="#15803d"/>
        <rect x="45" y="110" width="10" height="30" fill="#78350f"/>
        <circle cx="50" cy="10" r="8" fill="#f59e0b"/>
      </svg>
    `;
    document.body.appendChild(tree);
    elements.push(tree);

    // Gift
    const gift = document.createElement('div');
    gift.className = 'ny-gift';
    gift.innerHTML = `
      <svg viewBox="0 0 60 60" fill="none" xmlns="http://www.w3.org/2000/svg">
        <rect x="5" y="10" width="50" height="40" rx="4" fill="#ec4899"/>
        <rect x="25" y="10" width="10" height="40" fill="#be185d"/>
        <rect x="5" y="25" width="50" height="10" fill="#be185d"/>
        <path d="M30 5 L30 15" stroke="#f59e0b" stroke-width="3"/>
        <circle cx="30" cy="5" r="5" fill="#f59e0b"/>
      </svg>
    `;
    document.body.appendChild(gift);
    elements.push(gift);

    // Snowman
    const snowman = document.createElement('div');
    snowman.className = 'ny-snowman';
    snowman.innerHTML = `
      <svg viewBox="0 0 80 100" fill="none" xmlns="http://www.w3.org/2000/svg">
        <circle cx="40" cy="80" r="25" fill="#ffffff" stroke="#e5e7eb" stroke-width="1"/>
        <circle cx="40" cy="45" r="18" fill="#ffffff" stroke="#e5e7eb" stroke-width="1"/>
        <circle cx="40" cy="18" r="12" fill="#ffffff" stroke="#e5e7eb" stroke-width="1"/>
        <circle cx="35" cy="15" r="2" fill="#1f2937"/>
        <circle cx="45" cy="15" r="2" fill="#1f2937"/>
        <path d="M40 22 Q45 25 40 28" stroke="#f97316" stroke-width="2" fill="none"/>
        <circle cx="40" cy="50" r="2" fill="#1f2937"/>
        <circle cx="40" cy="58" r="2" fill="#1f2937"/>
        <circle cx="40" cy="66" r="2" fill="#1f2937"/>
      </svg>
    `;
    document.body.appendChild(snowman);
    elements.push(snowman);

    // Star
    const star = document.createElement('div');
    star.className = 'ny-star';
    star.innerHTML = `
      <svg viewBox="0 0 40 40" fill="none" xmlns="http://www.w3.org/2000/svg">
        <path d="M20 2 L24 14 L38 14 L27 22 L31 36 L20 28 L9 36 L13 22 L2 14 L16 14 Z" fill="#f59e0b"/>
      </svg>
    `;
    document.body.appendChild(star);
    elements.push(star);

    // Lights
    const lights = document.createElement('div');
    lights.className = 'ny-lights';
    document.body.appendChild(lights);
    elements.push(lights);

    // Hat on logo
    const hat = document.createElement('div');
    hat.className = 'ny-hat';
    hat.innerHTML = `
      <svg viewBox="0 0 50 30" fill="none" xmlns="http://www.w3.org/2000/svg">
        <path d="M5 20 L5 10 Q25 0 45 10 L45 20 Z" fill="#ec4899"/>
        <circle cx="25" cy="8" r="6" fill="#f59e0b"/>
        <rect x="0" y="20" width="50" height="4" fill="#be185d"/>
      </svg>
    `;
    const logo = document.querySelector('.logo-img, .rail .logo');
    if (logo) {
      logo.style.position = 'relative';
      logo.appendChild(hat);
      elements.push(hat);
    }
  }

  function updateCountdown() {
    const now = new Date();
    const newYear = new Date(now.getFullYear() + 1, 0, 1);
    const diff = newYear - now;
    
    if (diff <= 0) {
      document.getElementById('ny-days').textContent = '00';
      document.getElementById('ny-hours').textContent = '00';
      document.getElementById('ny-mins').textContent = '00';
      document.getElementById('ny-secs').textContent = '00';
      return;
    }

    const days = Math.floor(diff / (1000 * 60 * 60 * 24));
    const hours = Math.floor((diff % (1000 * 60 * 60 * 24)) / (1000 * 60 * 60));
    const mins = Math.floor((diff % (1000 * 60 * 60)) / (1000 * 60));
    const secs = Math.floor((diff % (1000 * 60)) / 1000);

    document.getElementById('ny-days').textContent = String(days).padStart(2, '0');
    document.getElementById('ny-hours').textContent = String(hours).padStart(2, '0');
    document.getElementById('ny-mins').textContent = String(mins).padStart(2, '0');
    document.getElementById('ny-secs').textContent = String(secs).padStart(2, '0');
  }

  function animate() {
    if (!enabled) return;
    updateCountdown();
    animationId = requestAnimationFrame(animate);
  }

  function start() {
    if (enabled) return;
    if (!isHolidaySeason()) return;
    
    enabled = true;
    createElements();
    animate();
  }

  function stop() {
    enabled = false;
    cancelAnimationFrame(animationId);
    elements.forEach(el => el.remove());
    elements = [];
  }

  // Reduced motion
  const mediaQuery = window.matchMedia('(prefers-reduced-motion: reduce)');
  mediaQuery.addEventListener('change', (e) => {
    if (e.matches) stop();
    else if (isHolidaySeason()) start();
  });

  // Start if holiday season
  if (isHolidaySeason() && !mediaQuery.matches) {
    setTimeout(start, 2500);
  }

  window.NewYear2 = { start, stop };
})();