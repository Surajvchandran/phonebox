// Job 4 - Night Shift: bedside clock that dims at night, with an alarm.
PhoneBox.register({
  id: 'nightshift', title: 'Night', icon: '🌙', order: 4,
  mount(root, pb) {
    const get = (k, d) => { try { return localStorage.getItem('pb_' + k) || d; } catch (e) { return d; } };
    const set = (k, v) => { try { localStorage.setItem('pb_' + k, v); } catch (e) {} };
    const clock = pb.el('div', { class: 'clock' }, '--:--'), sub = pb.el('div', { class: 'sub-c' });
    const dimFrom = pb.el('input', { type: 'time', value: get('dimFrom', '22:00') });
    const dimTo = pb.el('input', { type: 'time', value: get('dimTo', '07:00') });
    const alarm = pb.el('input', { type: 'time', value: get('alarm', '') });
    const alarmOn = pb.el('input', { type: 'checkbox' }); alarmOn.checked = get('alarmOn', '0') === '1';
    dimFrom.onchange = () => set('dimFrom', dimFrom.value); dimTo.onchange = () => set('dimTo', dimTo.value);
    alarm.onchange = () => set('alarm', alarm.value);
    alarmOn.onchange = () => { set('alarmOn', alarmOn.checked ? '1' : '0'); if (alarmOn.checked) { pb.beep(440, 80); lock(); } };
    root.append(clock, sub, pb.el('div', { class: 'card' },
      pb.el('label', { class: 't' }, 'Dim from', dimFrom), pb.el('label', { class: 't' }, 'Back to day at', dimTo),
      pb.el('label', { class: 't' }, 'Alarm', alarm), pb.el('label', { class: 't' }, 'Alarm on', alarmOn),
      pb.el('div', { class: 'sub' }, 'Tip: set Android to stay awake while charging (Developer options) so the clock stays on.')));
    const mins = v => { const [h, m] = (v || '0:0').split(':').map(Number); return h * 60 + m; };
    let ringing = null, firedFor = '', lastNight = null;
    async function lock() { try { pb.wl = await navigator.wakeLock.request('screen'); } catch (e) {} }
    document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') lock(); });
    lock();
    function ring() {
      if (ringing) return;
      const o = pb.el('div', { class: 'alarm' }, pb.el('div', { class: 'big' }, 'Wake up'),
        pb.el('button', { class: 'btn', onclick: () => { clearInterval(ringing); ringing = null; o.remove(); } }, 'Stop'));
      document.body.append(o);
      const go = () => { pb.beep(880, 300); pb.vibrate([400, 200, 400]); };
      go(); ringing = setInterval(go, 900);
    }
    function tick() {
      const d = new Date(), hhmm = d.toTimeString().slice(0, 5), nowM = d.getHours() * 60 + d.getMinutes();
      clock.textContent = hhmm;
      sub.textContent = d.toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric' }) +
        (alarmOn.checked && alarm.value ? ' · alarm ' + alarm.value : '');
      const f = mins(dimFrom.value), t = mins(dimTo.value);
      const night = f <= t ? (nowM >= f && nowM < t) : (nowM >= f || nowM < t);
      if (window.Android && Android.setBrightness) {        // installed app: real screen brightness
        if (night !== lastNight) { Android.setBrightness(night ? 0.01 : -1); lastNight = night; }
        document.getElementById('dim').style.opacity = 0;
      } else {                                             // browser: can't set brightness, so darken the screen
        document.getElementById('dim').style.opacity = night ? 0.92 : 0;
      }
      if (alarmOn.checked && alarm.value === hhmm && firedFor !== hhmm + d.getDate()) { firedFor = hhmm + d.getDate(); ring(); }
    }
    tick(); setInterval(tick, 1000);
  },
});
