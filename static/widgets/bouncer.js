// Job 2 - Bouncer: see running apps, end a frozen one with one tap.
PhoneBox.register({
  id: 'bouncer', title: 'Bouncer', icon: '🚪', order: 2,
  mount(root, pb) {
    const list = pb.el('div', { class: 'card' });
    root.append(pb.el('h2', {}, 'Running apps'), list);
    let timer = null, armed = null;
    async function load() {
      try {
        const rows = await pb.api('/api/procs');
        list.replaceChildren(...rows.map(g => {
          const isArmed = armed === g.name;
          const btn = g.protected ? pb.el('span', { class: 'tag' }, 'system') :
            pb.el('button', { class: 'btn ' + (isArmed ? 'end' : ''), onclick: async () => {
              if (!isArmed) { armed = g.name; setTimeout(() => { if (armed === g.name) { armed = null; load(); } }, 4000); return load(); }
              armed = null; btn.disabled = true;
              const r = await pb.api('/api/kill', { name: g.name });
              pb.vibrate(r.ok ? 60 : [100, 50, 100]); load();
            } }, isArmed ? 'Tap again to END' : 'End');
          return pb.el('div', { class: 'row' + (g.frozen ? ' frozen' : '') },
            pb.el('div', {}, pb.el('div', { class: 'nm' }, g.name + (g.pids.length > 1 ? ` ×${g.pids.length}` : '')),
              pb.el('div', { class: 'sub' }, `${g.mem_mb} MB · ${g.cpu}% CPU` + (g.frozen ? ' · not responding' : ''))), btn);
        }));
      } catch (e) { list.textContent = 'Could not load.'; }
    }
    pb.on('tab', id => { clearInterval(timer); if (id === 'bouncer') { load(); timer = setInterval(load, 4000); } });
  },
});
