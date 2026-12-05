/**
 * Liquid - WebGL Background Animation
 * Creates a liquid/fluid simulation background
 */

(function() {
  'use strict';

  const canvas = document.getElementById('scene');
  if (!canvas) return;

  const gl = canvas.getContext('webgl', { alpha: true, antialias: true });
  if (!gl) return;

  let width = 0, height = 0;
  let time = 0;
  let animationId = null;
  let mouseX = 0.5, mouseY = 0.5;
  let targetMouseX = 0.5, targetMouseY = 0.5;

  // Shaders
  const vertexShaderSource = `
    attribute vec2 a_position;
    varying vec2 v_uv;
    void main() {
      v_uv = a_position * 0.5 + 0.5;
      gl_Position = vec4(a_position, 0.0, 1.0);
    }
  `;

  const fragmentShaderSource = `
    precision highp float;
    varying vec2 v_uv;
    uniform float u_time;
    uniform vec2 u_resolution;
    uniform vec2 u_mouse;
    uniform vec3 u_color1;
    uniform vec3 u_color2;

    // Noise functions
    vec3 mod289(vec3 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
    vec4 mod289(vec4 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
    vec4 permute(vec4 x) { return mod289(((x*34.0)+1.0)*x); }
    vec4 taylorInvSqrt(vec4 r) { return 1.79284291400159 - 0.85373472095314 * r; }

    float snoise(vec3 v) {
      const vec2 C = vec2(1.0/6.0, 1.0/3.0);
      const vec4 D = vec4(0.0, 0.5, 1.0, 2.0);
      vec3 i  = floor(v + dot(v, C.yyy));
      vec3 x0 = v - i + dot(i, C.xxx);
      vec3 g = step(x0.yzx, x0.xyz);
      vec3 l = 1.0 - g;
      vec3 i1 = min(g.xyz, l.zxy);
      vec3 i2 = max(g.xyz, l.zxy);
      vec3 x1 = x0 - i1 + C.xxx;
      vec3 x2 = x0 - i2 + C.yyy;
      vec3 x3 = x0 - D.yyy;
      i = mod289(i);
      vec4 p = permute(permute(permute(i.z + vec4(0.0, i1.z, i2.z, 1.0)) + i.y + vec4(0.0, i1.y, i2.y, 1.0)) + i.x + vec4(0.0, i1.x, i2.x, 1.0));
      float n_ = 0.142857142857;
      vec3 ns = n_ * D.wyz - D.xzx;
      vec4 j = p - 49.0 * floor(p * ns.z * ns.z);
      vec4 x_ = floor(j * ns.z);
      vec4 y_ = floor(j - 7.0 * x_);
      vec4 x = x_ * ns.x + ns.yyyy;
      vec4 y = y_ * ns.x + ns.yyyy;
      vec4 h = 1.0 - abs(x) - abs(y);
      vec4 b0 = vec4(x.xy, y.xy);
      vec4 b1 = vec4(x.zw, y.zw);
      vec4 s0 = floor(b0) * 2.0 + 1.0;
      vec4 s1 = floor(b1) * 2.0 + 1.0;
      vec4 sh = -step(h, vec4(0.0));
      vec4 a0 = b0.xzyw + s0.xzyw * sh.xxyy;
      vec4 a1 = b1.xzyw + s1.xzyw * sh.zzww;
      vec3 p0 = vec3(a0.xy, h.x);
      vec3 p1 = vec3(a0.zw, h.y);
      vec3 p2 = vec3(a1.xy, h.z);
      vec3 p3 = vec3(a1.zw, h.w);
      vec4 norm = taylorInvSqrt(vec4(dot(p0,p0), dot(p1,p1), dot(p2,p2), dot(p3,p3)));
      p0 *= norm.x; p1 *= norm.y; p2 *= norm.z; p3 *= norm.w;
      vec4 m = max(0.6 - vec4(dot(x0,x0), dot(x1,x1), dot(x2,x2), dot(x3,x3)), 0.0);
      m = m * m;
      return 42.0 * dot(m*m, vec4(dot(p0,x0), dot(p1,x1), dot(p2,x2), dot(p3,x3)));
    }

    float fbm(vec3 p) {
      float value = 0.0;
      float amplitude = 0.5;
      for (int i = 0; i < 5; i++) {
        value += amplitude * snoise(p);
        p *= 2.0;
        amplitude *= 0.5;
      }
      return value;
    }

    vec3 hsv2rgb(vec3 c) {
      vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
      vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
      return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
    }

    void main() {
      vec2 uv = v_uv;
      vec2 center = vec2(0.5);
      
      // Mouse influence
      float dist = distance(uv, u_mouse);
      float mouseInfluence = smoothstep(0.5, 0.0, dist) * 0.5;
      
      // Time-based animation
      vec3 p = vec3(uv * 3.0, u_time * 0.3);
      
      // Flow field
      float flow = fbm(p + vec3(u_time * 0.1, u_time * 0.05, 0.0));
      flow += fbm(p * 2.0 + vec3(u_time * 0.2, -u_time * 0.1, 100.0)) * 0.5;
      flow += fbm(p * 4.0 + vec3(-u_time * 0.15, u_time * 0.1, 200.0)) * 0.25;
      
      // Add mouse swirl
      vec2 toMouse = u_mouse - uv;
      float swirl = atan(toMouse.y, toMouse.x) * 0.5;
      flow += sin(swirl * 10.0 + u_time * 2.0) * mouseInfluence * 0.5;
      
      // Color based on flow
      float hue = flow * 0.5 + u_time * 0.1;
      vec3 col1 = hsv2rgb(vec3(fract(hue), 0.6, 0.8));
      vec3 col2 = hsv2rgb(vec3(fract(hue + 0.3), 0.5, 0.6));
      
      // Blend with theme colors
      vec3 theme1 = u_color1;
      vec3 theme2 = u_color2;
      
      vec3 color = mix(theme1, theme2, flow * 0.5 + 0.5);
      color = mix(color, col1, 0.3);
      color = mix(color, col2, 0.2);
      
      // Vignette
      float vignette = 1.0 - distance(uv, center) * 1.2;
      color *= vignette;
      
      // Add subtle glow at mouse
      color += vec3(1.0) * mouseInfluence * 0.2;
      
      gl_FragColor = vec4(color, 0.6);
    }
  `;

  function createShader(gl, type, source) {
    const shader = gl.createShader(type);
    gl.shaderSource(shader, source);
    gl.compileShader(shader);
    if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
      console.error('Shader compile error:', gl.getShaderInfoLog(shader));
      gl.deleteShader(shader);
      return null;
    }
    return shader;
  }

  function createProgram(gl, vertexShader, fragmentShader) {
    const program = gl.createProgram();
    gl.attachShader(program, vertexShader);
    gl.attachShader(program, fragmentShader);
    gl.linkProgram(program);
    if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
      console.error('Program link error:', gl.getProgramInfoLog(program));
      return null;
    }
    return program;
  }

  // Compile shaders
  const vertexShader = createShader(gl, gl.VERTEX_SHADER, vertexShaderSource);
  const fragmentShader = createShader(gl, gl.FRAGMENT_SHADER, fragmentShaderSource);
  const program = createProgram(gl, vertexShader, fragmentShader);

  if (!program) return;

  // Get attribute/uniform locations
  const positionAttributeLocation = gl.getAttribLocation(program, 'a_position');
  const timeUniformLocation = gl.getUniformLocation(program, 'u_time');
  const resolutionUniformLocation = gl.getUniformLocation(program, 'u_resolution');
  const mouseUniformLocation = gl.getUniformLocation(program, 'u_mouse');
  const color1UniformLocation = gl.getUniformLocation(program, 'u_color1');
  const color2UniformLocation = gl.getUniformLocation(program, 'u_color2');

  // Create buffer
  const positionBuffer = gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER, positionBuffer);
  const positions = [
    -1, -1,
     1, -1,
    -1,  1,
    -1,  1,
     1, -1,
     1,  1,
  ];
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(positions), gl.STATIC_DRAW);

  // Resize handler
  function resize() {
    const dpr = window.devicePixelRatio || 1;
    width = canvas.clientWidth * dpr;
    height = canvas.clientHeight * dpr;
    if (canvas.width !== width || canvas.height !== height) {
      canvas.width = width;
      canvas.height = height;
    }
    gl.viewport(0, 0, width, height);
  }

  // Theme colors
  function getThemeColors() {
    const root = document.documentElement;
    const style = getComputedStyle(root);
    const c1 = style.getPropertyValue('--c1') || '#22d3ee';
    const c2 = style.getPropertyValue('--c2') || '#0891b2';
    return { c1: hexToRgb(c1), c2: hexToRgb(c2) };
  }

  function hexToRgb(hex) {
    const result = /^#?([a-f\d]{2})([a-f\d]{2})([a-f\d]{2})$/i.exec(hex);
    return result ? [
      parseInt(result[1], 16) / 255,
      parseInt(result[2], 16) / 255,
      parseInt(result[3], 16) / 255
    ] : [0.13, 0.82, 0.93];
  }

  // Render loop
  function render(timestamp) {
    time = timestamp * 0.001;
    
    // Smooth mouse follow
    mouseX += (targetMouseX - mouseX) * 0.05;
    mouseY += (targetMouseY - mouseY) * 0.05;

    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT);

    gl.useProgram(program);
    
    gl.enableVertexAttribArray(positionAttributeLocation);
    gl.bindBuffer(gl.ARRAY_BUFFER, positionBuffer);
    gl.vertexAttribPointer(positionAttributeLocation, 2, gl.FLOAT, false, 0, 0);

    gl.uniform1f(timeUniformLocation, time);
    gl.uniform2f(resolutionUniformLocation, width, height);
    gl.uniform2f(mouseUniformLocation, mouseX, mouseY);
    
    const colors = getThemeColors();
    gl.uniform3fv(color1UniformLocation, colors.c1);
    gl.uniform3fv(color2UniformLocation, colors.c2);

    gl.drawArrays(gl.TRIANGLES, 0, 6);

    animationId = requestAnimationFrame(render);
  }

  // Mouse/touch handlers
  function handleMove(clientX, clientY) {
    const rect = canvas.getBoundingClientRect();
    targetMouseX = (clientX - rect.left) / rect.width;
    targetMouseY = 1.0 - (clientY - rect.top) / rect.height;
    targetMouseX = Math.max(0, Math.min(1, targetMouseX));
    targetMouseY = Math.max(0, Math.min(1, targetMouseY));
  }

  canvas.addEventListener('mousemove', e => handleMove(e.clientX, e.clientY));
  canvas.addEventListener('touchmove', e => {
    if (e.touches[0]) handleMove(e.touches[0].clientX, e.touches[0].clientY);
  }, { passive: true });

  // Handle theme changes
  const observer = new MutationObserver(() => {
    // Theme colors will be picked up in render loop
  });
  observer.observe(document.documentElement, { attributes: true, attributeFilter: ['style', 'data-theme'] });

  // Start
  window.addEventListener('resize', resize);
  resize();
  render(0);

  // Cleanup on page hide
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) {
      cancelAnimationFrame(animationId);
    } else {
      render(0);
    }
  });

  // Expose for external control
  window.LiquidBg = {
    pause: () => cancelAnimationFrame(animationId),
    resume: () => render(0),
    setMouse: (x, y) => { targetMouseX = x; targetMouseY = y; }
  };
})();