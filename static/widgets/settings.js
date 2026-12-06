// Settings: theme, accent colour, text size, which tabs to show.
PhoneBox.register({
  id: 'settings', title: 'Settings', icon: '🎨', order: 99,
  mount(root, pb) {
    const t = pb.theme, save = () => pb.applyTheme(true);
    const sw = pb.el('div', { class: 'sw' });
    const drawPresets = () => sw.replaceChildren(...pb.presets.map(p => pb.el('button',
      { class: p === t.preset ? 'sel' : '', onclick: () => { t.preset = p; save(); drawPresets(); } }, p)));
    drawPresets();
    const accent = pb.el('input', { type: 'color', value: t.accent });
    accent.oninput = () => { t.accent = accent.value; save(); };
    const font = pb.el('input', { type: 'range', min: 80, max: 140, step: 5, value: t.font });
    font.oninput = () => { t.font = +font.value; save(); };
    const tabs = pb.el('div');
    const drawTabs = () => tabs.replaceChildren(...(pb.widgetList || []).filter(w => w.id !== 'settings').map(w => {
      const cb = pb.el('input', { type: 'checkbox' }); cb.checked = !t.hidden.includes(w.id);
      cb.onchange = () => { t.hidden = t.hidden.filter(x => x !== w.id); if (!cb.checked) t.hidden.push(w.id); save(); };
      return pb.el('label', { class: 't' }, w.title, cb);
    }));
    pb.on('tab', id => { if (id === 'settings') drawTabs(); });
    root.append(pb.el('h2', {}, 'Theme'), pb.el('div', { class: 'card' }, sw),
      pb.el('div', { class: 'card' }, pb.el('label', { class: 't' }, 'Accent colour', accent), pb.el('label', { class: 't' }, 'Text size', font)),
      pb.el('h2', {}, 'Tabs'), pb.el('div', { class: 'card' }, tabs),
      pb.el('div', { class: 'sub-c' }, 'Saved on this phone.'));
  },
});
