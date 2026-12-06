// Job 3 - Assistant: Claude Code status, and Allow / Deny from the phone.
PhoneBox.register({
  id: 'assistant', title: 'Assistant', icon: '✅', order: 3,
  mount(root, pb) {
    const pending = pb.el('div'), sessions = pb.el('div', { class: 'card' });
    root.append(pb.el('h2', {}, 'Claude Code'), pending, sessions);
    const seen = new Set(); let lastSig = '';
    const short = p => (p || '').split(/[\\/]/).filter(Boolean).slice(-2).join('/') || 'session';
    const summary = r => r.tool === 'Bash' ? (r.input.command || '') : r.input.file_path || r.input.url || JSON.stringify(r.input, null, 1);
    pb.on('claude', st => {
      st.pending.forEach(r => { if (!seen.has(r.id)) { seen.add(r.id); pb.vibrate([300, 100, 300]); pb.beep(660, 250); } });
      const sig = JSON.stringify(st); if (sig === lastSig) return; lastSig = sig;
      pending.replaceChildren(...st.pending.map(r => pb.el('div', { class: 'card' },
        pb.el('div', { class: 'row' }, pb.el('b', {}, 'Claude needs a yes'), pb.el('span', { class: 'tag waiting' }, 'waiting')),
        pb.el('div', { class: 'sub' }, `${r.tool} · ${short(r.cwd)}`),
        pb.el('pre', {}, summary(r).slice(0, 600)),
        pb.el('div', { class: 'btns' },
          pb.el('button', { class: 'btn no', onclick: () => pb.api('/api/permission/decide', { id: r.id, decision: 'deny' }) }, 'Deny'),
          pb.el('button', { class: 'btn go', onclick: () => pb.api('/api/permission/decide', { id: r.id, decision: 'allow' }) }, 'Allow')))));
      sessions.replaceChildren(...(st.sessions.length ? st.sessions.map(s => pb.el('div', { class: 'row' },
        pb.el('div', {}, pb.el('div', { class: 'nm' }, short(s.cwd)), pb.el('div', { class: 'sub' }, s.detail || '')),
        pb.el('span', { class: 'tag ' + s.status }, s.status))) : [pb.el('div', { class: 'empty' }, 'No Claude Code sessions yet. Set up the hooks (see README).')]));
    });
  },
});
