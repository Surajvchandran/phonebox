// Job 1 - Watchman: live PC heat, memory, graphics.
PhoneBox.register({
  id: 'watchman', title: 'Watchman', icon: '📟', order: 1,
  mount(root, pb) {
    const mk = (lbl) => {
      const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
      svg.setAttribute('viewBox', '0 0 100 100');
      svg.innerHTML = '<circle cx="50" cy="50" r="42" fill="none" stroke="#232a32" stroke-width="9"/>' +
        '<circle class="arc" cx="50" cy="50" r="42" fill="none" stroke="#3ddc84" stroke-width="9" stroke-linecap="round" transform="rotate(-90 50 50)" stroke-dasharray="264" stroke-dashoffset="264"/>' +
        '<text class="val" x="50" y="58" text-anchor="middle" fill="#e8edf2" font-size="26" font-weight="700">--</text>';
      const d = pb.el('div', { class: 'gauge' }, svg, pb.el('div', { class: 'lbl' }, lbl));
      return { d, set(pct, text) {
        const a = svg.querySelector('.arc');
        const p = Math.max(0, Math.min(100, pct || 0));
        a.setAttribute('stroke-dashoffset', 264 - 264 * p / 100);
        a.setAttribute('stroke', p > 85 ? '#ff5d5d' : p > 70 ? '#ffc531' : '#3ddc84');
        svg.querySelector('.val').textContent = text;
      } };
    };
    const heat = mk('Heat °C'), mem = mk('Memory'), gpu = mk('Graphics');
    const host = pb.el('div', { class: 'sub-c' }), detail = pb.el('div', { class: 'card sub-c' });
    root.append(pb.el('h2', {}, 'My PC'), pb.el('div', { class: 'card' }, pb.el('div', { class: 'gauges' }, heat.d, mem.d, gpu.d)), detail, host);
    const warned = {};
    pb.on('stats', s => {
      heat.set(s.heat, s.heat == null ? 'n/a' : Math.round(s.heat) + '°');
      mem.set(s.memory.percent, Math.round(s.memory.percent) + '%');
      gpu.set(s.gpu ? s.gpu.load : 0, s.gpu ? Math.round(s.gpu.load) + '%' : 'n/a');
      detail.textContent = `Memory ${s.memory.used_gb} / ${s.memory.total_gb} GB · CPU ${Math.round(s.cpu)}%` +
        (s.gpu ? ` · GPU ${Math.round(s.gpu.temp)}°C` : '') + (s.battery ? ` · Battery ${Math.round(s.battery.percent)}%` : '');
      host.textContent = s.host;
      // buzz once when something runs hot
      const hot = (s.heat || 0) > 90 || s.memory.percent > 95 || (s.gpu && s.gpu.load > 98 && s.gpu.temp > 88);
      if (hot && !warned.hot) { pb.vibrate([200, 100, 200]); warned.hot = true; }
      if (!hot) warned.hot = false;
    });
  },
});
