// PhoneBox core: tabs, polling, token handling, widget registry.
// Add a widget by dropping a .js file in static/widgets/ that calls PhoneBox.register({...}).
(function () {
  const q = new URLSearchParams(location.search);
  if (q.get('t')) {
    try { localStorage.setItem('pb_token', q.get('t')); } catch (e) {}
    history.replaceState({}, '', location.pathname); // hide token from the address bar
  }
  const token = (() => { try { return localStorage.getItem('pb_token') || ''; } catch (e) { return ''; } })();

  const listeners = { stats: [], claude: [] };
  const widgets = [];
  const pb = {
    token,
    async api(path, body) {
      const r = await fetch(path, {
        method: body === undefined ? 'GET' : 'POST',
        headers: { 'X-Token': token, 'Content-Type': 'application/json' },
        body: body === undefined ? undefined : JSON.stringify(body),
      });
      if (r.status === 401) throw new Error('unauthorised');
      return r.json();
    },
    on(evt, fn) { (listeners[evt] = listeners[evt] || []).push(fn); },
    emit(evt, data) { (listeners[evt] || []).forEach(f => { try { f(data); } catch (e) { console.error(e); } }); },
    vibrate(p) { try { navigator.vibrate && navigator.vibrate(p); } catch (e) {} },
    beep(freq = 880, ms = 200) {
      try {
        pb._ac = pb._ac || new (window.AudioContext || window.webkitAudioContext)();
        const o = pb._ac.createOscillator(), g = pb._ac.createGain();
        o.frequency.value = freq; o.connect(g); g.connect(pb._ac.destination);
        g.gain.value = 0.2; o.start(); o.stop(pb._ac.currentTime + ms / 1000);
      } catch (e) {}
    },
    el(tag, props, ...kids) {
      const e = document.createElement(tag);
      Object.entries(props || {}).forEach(([k, v]) => k === 'class' ? e.className = v : k.startsWith('on') ? e.addEventListener(k.slice(2), v) : e.setAttribute(k, v));
      kids.flat().forEach(k => e.append(k));
      return e;
    },
    register(w) { widgets.push(w); },
    setConn(ok) { const c = document.getElementById('conn'); c.textContent = ok ? 'live' : 'offline'; c.className = 'conn ' + (ok ? 'on' : 'off'); },
  };
  window.PhoneBox = pb;

  // ---- theme (set in the Settings tab, saved on the phone)
  const PRESETS = {
    dark:   { bg: '#0b0d10', card: '#14181d', line: '#232a32', fg: '#e8edf2', mut: '#7d8894' },
    amoled: { bg: '#000000', card: '#0a0a0a', line: '#1a1a1a', fg: '#f2f2f2', mut: '#7a7a7a' },
    light:  { bg: '#f4f6f8', card: '#ffffff', line: '#dde2e8', fg: '#14181d', mut: '#667280' },
    neon:   { bg: '#07060f', card: '#110e20', line: '#2a2150', fg: '#e8e6ff', mut: '#8a84c0' },
  };
  pb.presets = Object.keys(PRESETS);
  pb.theme = Object.assign({ preset: 'dark', accent: '#ffc531', font: 100, hidden: [] },
    (() => { try { return JSON.parse(localStorage.getItem('pb_theme')) || {}; } catch (e) { return {}; } })());
  pb.applyTheme = function (save) {
    const t = pb.theme, c = PRESETS[t.preset] || PRESETS.dark, r = document.documentElement.style;
    r.setProperty('--bg', c.bg); r.setProperty('--card', c.card); r.setProperty('--line', c.line);
    r.setProperty('--fg', c.fg); r.setProperty('--mut', c.mut); r.setProperty('--acc', t.accent);
    r.fontSize = (t.font / 100 * 16) + 'px';
    document.querySelectorAll('nav button').forEach(b => { b.style.display = (t.hidden.includes(b.dataset.id) && b.dataset.id !== 'settings') ? 'none' : ''; });
    if (save) { try { localStorage.setItem('pb_theme', JSON.stringify(t)); } catch (e) {} }
  };
  pb.applyTheme(false);

  async function boot() {
    let files = [];
    try { files = await pb.api('/api/widgets'); } catch (e) {
      document.getElementById('views').textContent = 'Not authorised. Re-open the link printed by agent.py.'; return;
    }
    await Promise.all(files.map(f => new Promise(res => {
      const s = document.createElement('script'); s.src = 'widgets/' + f; s.onload = s.onerror = res; document.body.append(s);
    })));
    widgets.sort((a, b) => (a.order || 99) - (b.order || 99));
    const views = document.getElementById('views'), tabs = document.getElementById('tabs');
    widgets.forEach((w, i) => {
      const v = pb.el('section', { class: 'view', id: 'v-' + w.id });
      views.append(v);
      const b = pb.el('button', { onclick: () => show(w.id) }, pb.el('span', { class: 'ic' }, w.icon), w.title);
      b.dataset.id = w.id; tabs.append(b);
      try { w.mount(v, pb); } catch (e) { v.textContent = 'Widget error: ' + e.message; }
    });
    let start = 'watchman'; try { start = localStorage.getItem('pb_tab') || start; } catch (e) {}
    pb.widgetList = widgets.map(w => ({ id: w.id, title: w.title }));
    pb.applyTheme(false);
    if (window.Android && Android.openSettings) {
      const g = pb.el('button', { class: 'gear', onclick: () => Android.openSettings() }, '⚙');
      document.querySelector('header').append(g);
    }
    show(widgets.find(w => w.id === start) ? start : widgets[0].id);
    tick(); setInterval(tick, 2000);
    tickClaude(); setInterval(tickClaude, 1500);
  }
  function show(id) {
    document.querySelectorAll('.view').forEach(v => v.classList.toggle('active', v.id === 'v-' + id));
    document.querySelectorAll('nav button').forEach(b => b.classList.toggle('active', b.dataset.id === id));
    try { localStorage.setItem('pb_tab', id); } catch (e) {}
    pb.emit('tab', id);
  }
  async function tick() {
    try { pb.emit('stats', await pb.api('/api/stats')); pb.setConn(true); } catch (e) { pb.setConn(false); }
  }
  async function tickClaude() {
    try { pb.emit('claude', await pb.api('/api/claude')); } catch (e) {}
  }
  boot();
})();
