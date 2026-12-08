'use strict';
{
/* ============ storage ============ */
const KEY = 'bilanciafit.v1';
const blank = () => ({ profiles: [], current: null, ms: [], cfg: { unit: 'kg', useZ: '1', map: null, zmap: null, devName: '' } });
let S;
try { S = JSON.parse(localStorage.getItem(KEY)) || blank(); } catch (e) { S = blank(); }
S.cfg = Object.assign(blank().cfg, S.cfg || {});
const save = () => { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) { toast('Impossibile salvare i dati'); } };
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
const $ = id => document.getElementById(id);
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

/* ============ units ============ */
const fmtW = (kg, unit = S.cfg.unit) => {
  if (kg == null || isNaN(kg)) return '—';
  if (unit === 'lb') return (kg * 2.20462).toFixed(1);
  if (unit === 'st') { const lb = kg * 2.20462; return Math.floor(lb / 14) + ':' + (lb % 14).toFixed(1); }
  return kg.toFixed(1);
};
const uLbl = () => S.cfg.unit;

/* ============ body composition ============ */
const prof = id => S.profiles.find(p => p.id === id);
const ageOf = p => { if (!p.birth) return 35; const b = new Date(p.birth + 'T12:00'), n = new Date(); let a = n.getFullYear() - b.getFullYear(); if (n < new Date(n.getFullYear(), b.getMonth(), b.getDate())) a--; return Math.max(1, a); };
function comp(m, p) {
  const w = m.w, h = p.height || 170, age = ageOf(p), male = p.sex === 'm';
  const bmi = w / ((h / 100) ** 2);
  const r = { w, bmi };
  if (p.baby) return r;
  const z = S.cfg.useZ === '1' && m.z >= 200 && m.z <= 1500 ? m.z : null;
  let ffm;
  if (m.fatScale) ffm = w * (1 - m.fatScale / 100);
  else if (z) ffm = male ? -10.68 + 0.65 * h * h / z + 0.26 * w + 0.02 * z : -9.53 + 0.69 * h * h / z + 0.17 * w + 0.02 * z; // Sun et al. 2003
  else { const bf = 1.2 * bmi + 0.23 * age - 10.8 * (male ? 1 : 0) - 5.4; ffm = w * (1 - Math.min(60, Math.max(3, bf)) / 100); } // Deurenberg 1991
  if (p.athlete && !z && !m.fatScale) ffm = Math.min(w * 0.95, ffm * 1.06);
  ffm = Math.min(w * 0.97, Math.max(w * 0.4, ffm));
  r.fat = (w - ffm) / w * 100;
  r.water = 0.732 * ffm / w * 100;
  r.bone = ffm * 0.05;
  r.muscle = ffm - r.bone;
  r.bmr = 370 + 21.6 * ffm; // Katch-McArdle
  r.src = m.fatScale ? 'bilancia' : z ? 'impedenza' : 'stima';
  return r;
}
function ranges(p) {
  const male = p.sex === 'm', a = ageOf(p);
  const f = male ? (a < 40 ? [8, 20] : a < 60 ? [11, 22] : [13, 25]) : (a < 40 ? [21, 33] : a < 60 ? [23, 34] : [24, 36]);
  return { bmi: [18.5, 25], fat: f, water: male ? [50, 65] : [45, 60], musclePct: [100 - f[1] - 5, 100 - f[0] - 5],
    bone: male ? (p._w < 65 ? [2.4, 2.8] : p._w < 95 ? [2.8, 3.4] : [3.1, 3.9]) : (p._w < 50 ? [1.7, 2.1] : p._w < 75 ? [2.0, 2.6] : [2.3, 2.9]) };
}
const level = (v, [lo, hi]) => v < lo ? 'LOW' : v > hi ? 'HIGH' : 'STD';
const LV = { LOW: 'BASSO', STD: 'NORMALE', HIGH: 'ALTO' };
const METRICS = [
  { k: 'w', n: 'Peso', f: v => fmtW(v) + ' ' + uLbl() },
  { k: 'bmi', n: 'BMI', f: v => v.toFixed(1), r: 'bmi', info: 'Indice di massa corporea = peso (kg) / altezza (m)². Normale 18,5–25.' },
  { k: 'fat', n: 'Grasso corporeo', f: v => v.toFixed(1) + ' %', r: 'fat', info: 'Percentuale di massa grassa (BFR). Calcolata dall\'impedenza misurata dalla bilancia quando disponibile, altrimenti stimata da BMI, età e sesso.' },
  { k: 'muscle', n: 'Massa muscolare', f: v => fmtW(v) + ' ' + uLbl(), r: 'musclePct', pct: true, info: 'Massa magra esclusa la massa ossea.' },
  { k: 'water', n: 'Acqua corporea', f: v => v.toFixed(1) + ' %', r: 'water', info: 'Circa il 73% della massa magra è acqua.' },
  { k: 'bone', n: 'Massa ossea', f: v => fmtW(v) + ' ' + uLbl(), r: 'bone', info: 'Stima del contenuto minerale osseo.' },
  { k: 'bmr', n: 'Fabbisogno a riposo', f: v => Math.round(v) + ' kcal', info: 'Metabolismo basale (formula Katch-McArdle): calorie bruciate a riposo in un giorno. Moltiplica per 1,4–1,8 a seconda dell\'attività.' }
];

/* ============ UI helpers ============ */
let tt;
function toast(msg) { const t = $('toast'); t.textContent = msg; t.classList.add('on'); clearTimeout(tt); tt = setTimeout(() => t.classList.remove('on'), 2600); }
const cur = () => prof(S.current);
const msOf = pid => S.ms.filter(m => m.pid === pid).sort((a, b) => a.t - b.t);
const dt = t => new Date(t).toLocaleString('it-IT', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });

function dialog(html, onSubmit) {
  const d = $('dlg'), f = $('dlgForm');
  f.innerHTML = html;
  f.onsubmit = e => {
    if (e.submitter && e.submitter.value === 'cancel') return;
    e.preventDefault();
    if (onSubmit(new FormData(f), e.submitter && e.submitter.value) !== false) d.close();
  };
  d.showModal();
}

/* ============ profiles ============ */
function editProfile(p, baby) {
  const n = p || { id: uid(), name: '', sex: 'm', birth: '', height: baby ? 60 : 170, target: '', athlete: false, baby: !!baby };
  const parents = S.profiles.filter(x => !x.baby);
  dialog(`<h3>${p ? 'Modifica profilo' : baby ? 'Nuovo profilo bimbo' : 'Nuovo profilo'}</h3>
    <label>Nome</label><input name="name" required maxlength="30" value="${esc(n.name)}">
    <div class="grid2"><div><label>Sesso</label><select name="sex"><option value="m"${n.sex === 'm' ? ' selected' : ''}>Uomo</option><option value="f"${n.sex === 'f' ? ' selected' : ''}>Donna</option></select></div>
    <div><label>Data di nascita</label><input type="date" name="birth" required value="${esc(n.birth)}"></div></div>
    <div class="grid2"><div><label>Altezza (cm)</label><input type="number" name="height" required min="40" max="230" value="${esc(n.height)}"></div>
    <div><label>Peso obiettivo (kg)</label><input type="number" step="0.1" name="target" value="${esc(n.target)}"></div></div>
    ${n.baby ? `<label>Genitore che lo tiene in braccio</label><select name="parent">${parents.map(x => `<option value="${esc(x.id)}"${x.id === n.parent ? ' selected' : ''}>${esc(x.name)}</option>`).join('')}</select>`
      : `<label><input type="checkbox" name="athlete" style="width:auto;min-height:0"${n.athlete ? ' checked' : ''}> Modalità atleta (molto allenato)</label>`}
    <div class="row" style="margin-top:16px">${p ? '<button value="del" formnovalidate>Elimina</button>' : ''}<button value="cancel" formnovalidate>Annulla</button><button class="pri" value="ok">Salva</button></div>`,
  (fd, act) => {
    if (act === 'del') {
      if (S.profiles.length < 2) { toast('Serve almeno un profilo'); return false; }
      const nm = S.ms.filter(m => m.pid === n.id).length;
      dialog(`<h3>Eliminare ${esc(n.name)}?</h3><p>Verranno cancellate anche ${nm} misurazioni.</p><div class="row"><button value="cancel" formnovalidate>Annulla</button><button class="pri" value="ok">Elimina</button></div>`, () => {
        S.profiles = S.profiles.filter(x => x.id !== n.id); S.ms = S.ms.filter(m => m.pid !== n.id);
        if (S.current === n.id) S.current = S.profiles[0].id; save(); render();
      });
      return false;
    }
    n.name = fd.get('name').trim(); n.sex = fd.get('sex'); n.birth = fd.get('birth'); n.height = +fd.get('height');
    n.target = fd.get('target') ? +fd.get('target') : ''; n.athlete = fd.get('athlete') === 'on';
    if (n.baby) n.parent = fd.get('parent');
    if (!p) { S.profiles.push(n); S.current = n.id; }
    save(); render();
  });
}

/* ============ measurements ============ */
function addMeasurement(w, z, extra = {}) {
  const p = cur(); if (!p) return;
  let m;
  if (p.baby) {
    if (!baby.self) { baby.self = w; renderBaby(); toast('Peso adulto registrato. Ora risali con il bimbo in braccio.'); return; }
    const bw = w - baby.self;
    if (bw <= 0.3) { toast('Differenza troppo piccola: riprova'); return; }
    m = { id: uid(), pid: p.id, t: Date.now(), w: Math.round(bw * 100) / 100 };
    baby.self = null;
  } else m = Object.assign({ id: uid(), pid: p.id, t: Date.now(), w: Math.round(w * 100) / 100, z: z || null }, extra);
  S.ms.push(m); save(); render();
  toast('Misurazione salvata: ' + fmtW(m.w) + ' ' + uLbl());
}
const baby = { self: null };
function renderBaby() {
  const p = cur(), b = $('babyBox');
  b.hidden = !(p && p.baby);
  if (b.hidden) return;
  const par = prof(p.parent);
  b.innerHTML = baby.self
    ? `<h3>Passo 2 di 2</h3><p class="mute" style="margin:0">Adulto: ${fmtW(baby.self)} ${uLbl()}. Scendi, aspetta che la bilancia si spenga, poi risali con ${esc(p.name)} in braccio.</p><div class="row" style="margin-top:10px"><button id="babyReset">Ricomincia</button></div>`
    : `<h3>Pesa ${esc(p.name)}</h3><p class="mute" style="margin:0">Passo 1 di 2: sali da solo${par ? ' (' + esc(par.name) + ')' : ''}. Poi risali con il bimbo in braccio: l'app calcola la differenza.</p>`;
  const r = $('babyReset'); if (r) r.onclick = () => { baby.self = null; renderBaby(); };
}

function manualEntry() {
  dialog(`<h3>Inserisci a mano</h3><label>Peso (kg)</label><input name="w" type="number" step="0.1" min="0.5" max="250" required inputmode="decimal">
    ${cur() && !cur().baby ? '<label>Grasso corporeo % (facoltativo)</label><input name="f" type="number" step="0.1" min="3" max="70" inputmode="decimal">' : ''}
    <div class="row" style="margin-top:16px"><button value="cancel" formnovalidate>Annulla</button><button class="pri" value="ok">Salva</button></div>`,
  fd => { const f = fd.get('f'); addMeasurement(+fd.get('w'), null, f ? { fatScale: +f } : {}); });
}

/* ============ render ============ */
function render() {
  if (!S.profiles.length) return firstRun();
  if (!cur()) S.current = S.profiles[0].id;
  $('who').innerHTML = S.profiles.map(p => `<option value="${esc(p.id)}"${p.id === S.current ? ' selected' : ''}>${esc(p.name)}${p.baby ? ' (bimbo)' : ''}</option>`).join('');
  const p = cur(), list = msOf(p.id), last = list[list.length - 1];
  renderBaby();
  if (!bleLive) $('lcd').innerHTML = (last ? fmtW(last.w) : '0.0') + `<small>${uLbl()}</small>`;
  $('lastWhen').textContent = last ? dt(last.t) + (last.z ? ' · impedenza ' + last.z + ' Ω' : '') : 'Nessuna misurazione ancora. Collega la bilancia o inserisci il peso a mano.';
  const tg = $('target');
  if (last && p.target) {
    const d = last.w - p.target;
    tg.hidden = false;
    tg.innerHTML = `<h3>Obiettivo ${fmtW(+p.target)} ${uLbl()}</h3><p style="margin:0">${Math.abs(d) < 0.15 ? 'Obiettivo raggiunto!' : `Mancano <b>${fmtW(Math.abs(d))} ${uLbl()}</b> da ${d > 0 ? 'perdere' : 'prendere'}.`}</p>`;
  } else tg.hidden = true;
  if (last) {
    const c = comp(last, p), prev = list[list.length - 2], cp = prev && comp(prev, p);
    p._w = last.w; const R = ranges(p);
    $('metrics').innerHTML = METRICS.filter(M => c[M.k] != null).map(M => {
      const v = c[M.k], lv = M.r && level(M.pct ? v / c.w * 100 : v, R[M.r]);
      const dv = cp && cp[M.k] != null ? v - cp[M.k] : null;
      return `<button class="m" data-k="${M.k}">${lv ? `<em class="tag ${lv}">${LV[lv]}</em>` : ''}<span>${M.n}</span><b>${M.f(v)}</b><span>${dv != null && Math.abs(dv) >= 0.05 ? (dv > 0 ? '▲ +' : '▼ −') + (M.k === 'bmr' ? Math.round(Math.abs(dv)) : ['w', 'muscle', 'bone'].includes(M.k) ? fmtW(Math.abs(dv)) : Math.abs(dv).toFixed(1)) : '&nbsp;'}</span></button>`;
    }).join('') + (c.src ? `<p class="mute" style="grid-column:1/-1;margin:4px 2px">Composizione: ${c.src === 'impedenza' ? 'calcolata dall\'impedenza misurata' : c.src === 'bilancia' ? 'valore inviato dalla bilancia' : 'stimata da peso, altezza, età e sesso'}.</p>` : '');
    document.querySelectorAll('.m').forEach(b => b.onclick = () => detail(b.dataset.k));
  } else $('metrics').innerHTML = '';
  renderHist(); renderStats(); renderProf(); renderSet();
}

function detail(k) {
  const p = cur(), list = msOf(p.id), last = list[list.length - 1]; if (!last) return;
  const M = METRICS.find(x => x.k === k), c = comp(last, p); p._w = last.w;
  let bar = '';
  if (M.r) {
    const [lo, hi] = ranges(p)[M.r], v = M.pct ? c[k] / c.w * 100 : c[k], span = hi - lo, min = lo - span, max = hi + span;
    const x = Math.min(100, Math.max(0, (v - min) / (max - min) * 100));
    bar = `<div class="bar"><i style="left:calc(${x}% - 2px)"></i></div><div class="row mute" style="font-size:13px"><span>Basso</span><span style="text-align:center">Normale ${M.pct ? lo.toFixed(0) + '–' + hi.toFixed(0) + ' %' : lo + '–' + hi}</span><span style="text-align:right">Alto</span></div>`;
  }
  dialog(`<h3>${M.n}</h3><p style="font-size:40px;margin:4px 0;font-variant-numeric:tabular-nums">${M.f(c[k])}</p>${bar}<p class="mute">${M.info || ''}</p>
    <div class="row"><button class="pri" value="stats">Vedi andamento</button><button value="cancel">Chiudi</button></div>`, (fd, act) => {
    if (act === 'stats') { stat.k = k; go('stats'); }
  });
}

function renderHist() {
  const p = cur(), list = msOf(p.id).reverse();
  $('histList').innerHTML = list.length ? list.map(m => {
    const c = comp(m, p);
    return `<li><div class="grow"><b>${fmtW(m.w)} ${uLbl()}</b><div class="mute">${dt(m.t)}${c.fat != null ? ' · grasso ' + c.fat.toFixed(1) + '%' : ''}</div></div><button data-del="${esc(m.id)}" aria-label="Elimina">Elimina</button></li>`;
  }).join('') : '<li class="mute">Nessuna misurazione.</li>';
  document.querySelectorAll('[data-del]').forEach(b => b.onclick = () => {
    const m = S.ms.find(x => x.id === b.dataset.del); if (!m) return;
    dialog(`<h3>Eliminare la misurazione?</h3><p>${fmtW(m.w)} ${uLbl()} del ${dt(m.t)}</p><div class="row"><button value="cancel" formnovalidate>Annulla</button><button class="pri" value="ok">Elimina</button></div>`, () => {
      S.ms = S.ms.filter(x => x.id !== m.id); save(); render(); toast('Misurazione eliminata');
    });
  });
}

/* ============ stats chart ============ */
const stat = { k: 'w', r: 30 };
const RANGES = [[7, '7 giorni'], [30, '30 giorni'], [90, '3 mesi'], [365, '1 anno'], [0, 'Tutto']];
function renderStats() {
  const p = cur(); if (!p) return;
  const ms = METRICS.filter(M => !p.baby || M.k === 'w' || M.k === 'bmi');
  if (!ms.find(M => M.k === stat.k)) stat.k = 'w';
  $('metricSeg').innerHTML = ms.map(M => `<button data-k="${M.k}" class="${M.k === stat.k ? 'on' : ''}">${M.n}</button>`).join('');
  $('rangeSeg').innerHTML = RANGES.map(([d, n]) => `<button data-r="${d}" class="${d === stat.r ? 'on' : ''}">${n}</button>`).join('');
  $('metricSeg').querySelectorAll('button').forEach(b => b.onclick = () => { stat.k = b.dataset.k; renderStats(); });
  $('rangeSeg').querySelectorAll('button').forEach(b => b.onclick = () => { stat.r = +b.dataset.r; renderStats(); });
  drawChart();
}
function drawChart() {
  const s = $('chart'), W = s.clientWidth, H = s.clientHeight, p = cur();
  if (!W || !p) return;
  const from = stat.r ? Date.now() - stat.r * 864e5 : 0;
  let pts = msOf(p.id).filter(m => m.t >= from).map(m => ({ t: m.t, v: comp(m, p)[stat.k] })).filter(x => x.v != null);
  if (stat.r === 365 || (!stat.r && pts.length > 60)) { // monthly average
    const g = {}; pts.forEach(x => { const d = new Date(x.t), k = d.getFullYear() * 12 + d.getMonth(); (g[k] = g[k] || []).push(x); });
    pts = Object.values(g).map(a => ({ t: a.reduce((s, x) => s + x.t, 0) / a.length, v: a.reduce((s, x) => s + x.v, 0) / a.length }));
  }
  const M = METRICS.find(x => x.k === stat.k), conv = ['w', 'muscle', 'bone'].includes(stat.k) && S.cfg.unit !== 'kg' ? 2.20462 : 1;
  if (pts.length < 1) { s.innerHTML = `<text x="${W / 2}" y="${H / 2}" text-anchor="middle" fill="currentColor" opacity=".6" font-size="14">Nessun dato nel periodo</text>`; $('chartInfo').textContent = ''; return; }
  const vs = pts.map(x => x.v * conv), lo = Math.min(...vs), hi = Math.max(...vs), pad = Math.max((hi - lo) * 0.15, 0.5);
  const y0 = lo - pad, y1 = hi + pad, t0 = pts[0].t, t1 = Math.max(pts[pts.length - 1].t, t0 + 1);
  const L = 40, R = 12, T = 12, B = 26;
  const X = t => pts.length === 1 ? (L + W - R) / 2 : L + (t - t0) / (t1 - t0) * (W - L - R), Y = v => T + (1 - (v - y0) / (y1 - y0)) * (H - T - B);
  const ticks = [0, 0.5, 1].map(f => y0 + f * (y1 - y0));
  const d = pts.map((x, i) => (i ? 'L' : 'M') + X(x.t).toFixed(1) + ',' + Y(x.v * conv).toFixed(1)).join('');
  const fd = t => new Date(t).toLocaleDateString('it-IT', { day: 'numeric', month: 'short' });
  s.innerHTML = ticks.map(v => `<line x1="${L}" x2="${W - R}" y1="${Y(v)}" y2="${Y(v)}" stroke="currentColor" opacity=".12"/><text x="${L - 6}" y="${Y(v) + 4}" text-anchor="end" font-size="11" fill="currentColor" opacity=".6">${v.toFixed(stat.k === 'bmr' ? 0 : 1)}</text>`).join('')
    + (p.target && stat.k === 'w' ? `<line x1="${L}" x2="${W - R}" y1="${Y(p.target * conv)}" y2="${Y(p.target * conv)}" stroke="#ff6b4a" stroke-dasharray="4 4" opacity="${p.target * conv > y0 && p.target * conv < y1 ? 1 : 0}"/>` : '')
    + `<path d="${d}" fill="none" stroke="#ff6b4a" stroke-width="2.5" stroke-linejoin="round"/>`
    + pts.map(x => `<circle cx="${X(x.t)}" cy="${Y(x.v * conv)}" r="3.5" fill="#ff6b4a"/>`).join('')
    + (W > 300 ? `<text x="${L}" y="${H - 6}" font-size="11" fill="currentColor" opacity=".6">${fd(t0)}</text><text x="${W - R}" y="${H - 6}" text-anchor="end" font-size="11" fill="currentColor" opacity=".6">${fd(t1)}</text>` : '');
  const first = pts[0].v, lastv = pts[pts.length - 1].v, dd = lastv - first;
  $('chartInfo').textContent = `${M.n}: ${pts.length} punti · variazione nel periodo ${dd >= 0 ? '+' : ''}${stat.k === 'bmr' ? Math.round(dd) : (dd * conv).toFixed(1)} · min ${M.f(Math.min(...pts.map(x => x.v)))} · max ${M.f(Math.max(...pts.map(x => x.v)))}`;
}
const chartRO = new ResizeObserver(drawChart); chartRO.observe($('chart'));

function renderProf() {
  $('profList').innerHTML = S.profiles.map(p => `<li><div class="grow"><b>${esc(p.name)}</b>${p.id === S.current ? ' ✓' : ''}<div class="mute">${p.baby ? 'Bimbo · ' : (p.sex === 'm' ? 'Uomo · ' : 'Donna · ')}${ageOf(p)} anni · ${p.height} cm${p.target ? ' · obiettivo ' + fmtW(+p.target) + ' ' + uLbl() : ''}</div></div><button data-use="${esc(p.id)}">Usa</button><button data-ed="${esc(p.id)}">Modifica</button></li>`).join('');
  document.querySelectorAll('[data-use]').forEach(b => b.onclick = () => { S.current = b.dataset.use; baby.self = null; save(); render(); go('home'); });
  document.querySelectorAll('[data-ed]').forEach(b => b.onclick = () => editProfile(prof(b.dataset.ed)));
}
function renderSet() {
  $('unit').value = S.cfg.unit; $('useZ').value = S.cfg.useZ;
  const m = S.cfg.map;
  $('scaleInfo').textContent = (S.cfg.devName ? 'Bilancia: ' + S.cfg.devName + '. ' : 'Nessuna bilancia associata. ')
    + (m ? (m.std ? 'Protocollo Bluetooth standard riconosciuto.' : `Lettura calibrata (byte ${m.off}, ÷${m.div}).`) + (S.cfg.zmap ? ` Impedenza al byte ${S.cfg.zmap.off}.` : ' Impedenza non ancora rilevata.') : 'Lettura non ancora calibrata.');
}

function firstRun() {
  dialog(`<h3>Benvenuto</h3><p class="mute">Crea il tuo profilo: altezza, età e sesso servono per calcolare BMI, grasso, muscoli, acqua, ossa e calorie.</p>
    <label>Nome</label><input name="name" required maxlength="30">
    <div class="grid2"><div><label>Sesso</label><select name="sex"><option value="m">Uomo</option><option value="f">Donna</option></select></div>
    <div><label>Data di nascita</label><input type="date" name="birth" required></div></div>
    <div class="grid2"><div><label>Altezza (cm)</label><input type="number" name="height" required min="100" max="230" value="170"></div>
    <div><label>Peso obiettivo (kg)</label><input type="number" step="0.1" name="target"></div></div>
    <div class="row" style="margin-top:16px"><button class="pri" value="ok">Inizia</button></div>`, fd => {
    const p = { id: uid(), name: fd.get('name').trim(), sex: fd.get('sex'), birth: fd.get('birth'), height: +fd.get('height'), target: fd.get('target') ? +fd.get('target') : '', athlete: false, baby: false };
    S.profiles.push(p); S.current = p.id; save(); render();
  });
}

/* ============ Bluetooth ============ */
const SVC = [0x181d, 0x181b, 0x180a, 0x180f, 0x1800, 0x1801, 0xfff0, 0xffe0, 0xffb0, 0xffa0, 0xffc0, 0xffd0, 0xfee7, 0xffe5, 0xfeb3, 0xfe95, 0xfce0, 0xf000,
  '0000fff0-0000-1000-8000-00805f9b34fb', '6e400001-b5a3-f393-e0a9-e50e24dcca9e', '0000ffe0-0000-1000-8000-00805f9b34fb', '49535343-fe7d-4ae5-8fa9-9fafd205e455'];
let dev = null, bleLive = false, logLines = [], pkts = [], stable = { v: null, n: 0, t0: 0, saved: false, z: null, fat: null };
const hex = b => Array.from(b, x => x.toString(16).padStart(2, '0')).join(' ');
const short = u => u.startsWith('0000') && u.endsWith('-0000-1000-8000-00805f9b34fb') ? u.slice(4, 8) : u;
function log(s) { logLines.push(new Date().toLocaleTimeString('it-IT') + ' ' + s); if (logLines.length > 400) logLines.shift(); $('log').textContent = logLines.slice(-80).join('\n'); }
function setState(txt, on) { $('btstate').textContent = txt; $('btdot').classList.toggle('on', !!on); }

async function connect() {
  if (!navigator.bluetooth) {
    dialog(`<h3>Bluetooth non disponibile</h3><p>Apri questa app con <b>Google Chrome</b> su Android, con il Bluetooth e la posizione attivi. Firefox e Samsung Internet non supportano il Bluetooth web.</p><div class="row"><button class="pri" value="ok">Ok</button></div>`, () => {});
    return;
  }
  try {
    setState('Cerco la bilancia… tocca la bilancia col piede');
    dev = await navigator.bluetooth.requestDevice({ acceptAllDevices: true, optionalServices: SVC });
    dev.addEventListener('gattserverdisconnected', () => { bleLive = false; setState('Bilancia scollegata — tocca «Collega» per riprovare'); $('lcd').classList.remove('blink'); $('btConnect').textContent = 'Ricollega'; });
    await openGatt();
  } catch (e) {
    log('ERR ' + e.message);
    setState(e.name === 'NotFoundError' ? 'Nessuna bilancia scelta' : 'Errore: ' + e.message);
  }
}
async function openGatt() {
  setState('Collegamento a ' + (dev.name || 'bilancia') + '…');
  const srv = await dev.gatt.connect();
  S.cfg.devName = dev.name || dev.id; save();
  const svcs = await srv.getPrimaryServices();
  let n = 0;
  for (const sv of svcs) {
    let chars = [];
    try { chars = await sv.getCharacteristics(); } catch (e) { continue; }
    for (const c of chars) {
      const pr = c.properties;
      log(`svc ${short(sv.uuid)} chr ${short(c.uuid)} [${['read', 'write', 'writeWithoutResponse', 'notify', 'indicate'].filter(k => pr[k]).join(',')}]`);
      if (pr.notify || pr.indicate) {
        try { await c.startNotifications(); c.addEventListener('characteristicvaluechanged', ev => onPacket(short(c.uuid), new Uint8Array(ev.target.value.buffer))); n++; } catch (e) { log('notify fail ' + short(c.uuid) + ' ' + e.message); }
      }
    }
  }
  bleLive = true;
  $('btConnect').textContent = 'Collegata';
  setState(n ? 'Collegata a ' + (dev.name || 'bilancia') + ' — sali sulla bilancia' : 'Collegata ma senza dati: vedi Diagnostica', true);
  $('calibCard').hidden = !!S.cfg.map;
  $('lcd').innerHTML = '0.0<small>' + uLbl() + '</small>';
}

const u16 = (b, o, le) => le ? b[o] | b[o + 1] << 8 : b[o] << 8 | b[o + 1];
function onPacket(ch, b) {
  log(ch + ' ← ' + hex(b));
  pkts.push({ ch, b, t: Date.now() }); if (pkts.length > 120) pkts.shift();
  let w = null, z = null, fat = null;
  if (ch === '2a9d' && b.length >= 3) { w = u16(b, 1, true) * (b[0] & 1 ? 0.01 / 2.20462 : 0.005); S.cfg.map = S.cfg.map || { std: true }; }
  else if (ch === '2a9c' && b.length >= 4) {
    const fl = u16(b, 0, true); let i = 2; fat = u16(b, i, true) * 0.1; i += 2;
    if (fl & 2) i += 7; if (fl & 4) i += 1;
    for (const bit of [8, 16, 32, 64, 128, 256]) if (fl & bit) i += 2;
    if (fl & 512 && i + 1 < b.length) { z = Math.round(u16(b, i, true) * 0.1); i += 2; }
    if (fl & 1024 && i + 1 < b.length) w = u16(b, i, true) * 0.005;
    stable.fat = fat > 0 ? fat : null; if (z) stable.z = z;
    S.cfg.map = S.cfg.map || { std: true };
  } else if (S.cfg.map && S.cfg.map.ch === ch && b.length >= S.cfg.map.off + 2 && (!S.cfg.map.len || S.cfg.map.len === b.length)) {
    w = u16(b, S.cfg.map.off, S.cfg.map.le) / S.cfg.map.div;
    const zm = S.cfg.zmap;
    if (zm && b.length >= zm.off + 2) { const zz = u16(b, zm.off, zm.le); if (zz >= 200 && zz <= 1500) stable.z = zz; }
  }
  if (w == null || w > 250) return;
  showLive(w);
}
function showLive(w) {
  const now = Date.now(), lcd = $('lcd');
  lcd.innerHTML = fmtW(w) + '<small>' + uLbl() + '</small>';
  if (w < 3) { if (stable.saved) setState('Collegata — pronta per una nuova misurazione', true); stable = { v: null, n: 0, t0: 0, saved: false, z: null, fat: null }; lcd.classList.remove('blink'); return; }
  if (stable.v != null && Math.abs(w - stable.v) < 0.06) stable.n++; else { stable.v = w; stable.n = 1; stable.t0 = now;}
  if (!stable.saved && stable.n >= 3 && now - stable.t0 > 1200) {
    stable.saved = true; lcd.classList.add('blink');
    setState('Peso stabile — resta fermo per la composizione…', true);
    if (!S.cfg.zmap && !S.cfg.map.std) setTimeout(detectZ, 3500);
    setTimeout(() => {
      addMeasurement(stable.v, stable.z, stable.fat ? { fatScale: stable.fat } : {});
      setState('Misurazione salvata — puoi scendere', true);
    }, 4500);
  }
}
/* learn which bytes carry the weight from what the user reads on the display */
function calibrate(kg) {
  const divs = [10, 100, 200, 20];
  for (let i = pkts.length - 1; i >= 0; i--) {
    const { ch, b } = pkts[i];
    for (const div of divs) for (let o = 0; o + 1 < b.length; o++) for (const le of [false, true]) {
      if (Math.abs(u16(b, o, le) / div - kg) <= 0.11) {
        const score = pkts.filter(q => q.ch === ch && q.b.length === b.length && u16(q.b, o, le) / div < 250).length;
        if (score >= 1) return { ch, off: o, le, div, len: b.length };
      }
    }
  }
  return null;
}
/* look for a 16-bit field that holds a plausible body impedance (200–1500 Ω) in the stable packets */
function detectZ() {
  const m = S.cfg.map; if (!m || m.std) return;
  const recent = pkts.filter(q => q.ch === m.ch && Date.now() - q.t < 8000);
  const cand = {};
  for (const q of recent) for (let o = 0; o + 1 < q.b.length; o++) for (const le of [false, true]) {
    if (o + 1 >= m.off && o <= m.off + 1) continue;
    const v = u16(q.b, o, le); if (v >= 300 && v <= 1000) { const k = o + (le ? 'l' : 'b'); cand[k] = (cand[k] || 0) + 1 + (o > m.off ? 0.1 : 0) + (le === m.le ? 0.05 : 0); }
  }
  const best = Object.entries(cand).sort((a, b) => b[1] - a[1])[0];
  if (best && best[1] >= 2) {
    S.cfg.zmap = { off: parseInt(best[0]), le: best[0].endsWith('l') };
    const q = recent[recent.length - 1]; stable.z = u16(q.b, S.cfg.zmap.off, S.cfg.zmap.le);
    save(); log('impedenza rilevata al byte ' + S.cfg.zmap.off + ' = ' + stable.z);
  }
}

/* ============ export / share ============ */
function download(name, text, type) {
  const a = document.createElement('a'); a.href = URL.createObjectURL(new Blob([text], { type })); a.download = name; document.body.appendChild(a); a.click();
  setTimeout(() => { URL.revokeObjectURL(a.href); a.remove(); }, 1000);
}
function csv() {
  const rows = [['profilo', 'data', 'peso_kg', 'impedenza_ohm', 'bmi', 'grasso_pct', 'muscoli_kg', 'acqua_pct', 'ossa_kg', 'bmr_kcal']];
  S.ms.slice().sort((a, b) => a.t - b.t).forEach(m => { const p = prof(m.pid); if (!p) return; const c = comp(m, p);
    rows.push([p.name, new Date(m.t).toLocaleString('it-IT'), m.w, m.z || '', c.bmi.toFixed(1), c.fat != null ? c.fat.toFixed(1) : '', c.muscle != null ? c.muscle.toFixed(1) : '', c.water != null ? c.water.toFixed(1) : '', c.bone != null ? c.bone.toFixed(2) : '', c.bmr != null ? Math.round(c.bmr) : '']); });
  return rows.map(r => r.map(x => /[;"\n]/.test(String(x)) ? '"' + String(x).replace(/"/g, '""') + '"' : x).join(';')).join('\n');
}
async function share() {
  const p = cur(), l = msOf(p.id).pop(); if (!l) return toast('Nessuna misurazione da condividere');
  const c = comp(l, p);
  const txt = `${p.name} – ${dt(l.t)}\nPeso ${fmtW(c.w)} ${uLbl()} · BMI ${c.bmi.toFixed(1)}` + (c.fat != null ? `\nGrasso ${c.fat.toFixed(1)}% · Muscoli ${fmtW(c.muscle)} ${uLbl()} · Acqua ${c.water.toFixed(1)}% · Ossa ${fmtW(c.bone)} ${uLbl()} · ${Math.round(c.bmr)} kcal` : '');
  try { if (navigator.share) await navigator.share({ text: txt }); else { await navigator.clipboard.writeText(txt); toast('Copiato negli appunti'); } } catch (e) { /* cancelled */ }
}

/* ============ navigation & events ============ */
function go(v) {
  document.querySelectorAll('section.view').forEach(s => s.classList.toggle('on', s.id === 'v-' + v));
  document.querySelectorAll('nav button').forEach(b => b.classList.toggle('on', b.dataset.v === v));
  if (v === 'stats') renderStats();
  window.scrollTo(0, 0);
}
document.querySelectorAll('nav button').forEach(b => b.onclick = () => go(b.dataset.v));
$('who').onchange = e => { S.current = e.target.value; baby.self = null; save(); render(); };
$('btConnect').onclick = () => { if (dev && !bleLive) openGatt().catch(e => { log('ERR ' + e.message); connect(); }); else if (!bleLive) connect(); };
$('btManual').onclick = manualEntry;
$('btShare').onclick = share;
$('btCalib').onclick = () => {
  const kg = parseFloat(String($('calibKg').value).replace(',', '.'));
  if (!(kg > 3)) return toast('Scrivi il peso mostrato sul display');
  if (!pkts.length) { $('calibInfo').textContent = 'Non ho ancora ricevuto dati dalla bilancia. Verifica che sia collegata e sali sulla pedana.'; return; }
  const m = calibrate(kg);
  if (!m) { $('calibInfo').textContent = 'Non ho trovato quel numero nei dati ricevuti. Controlla il valore e che la bilancia sia in kg, poi riprova. Se continua, copia il registro da Impostazioni › Diagnostica.'; return; }
  S.cfg.map = m; save(); log('calibrata: ' + JSON.stringify(m));
  $('calibCard').hidden = true; toast('Bilancia calibrata!');
  detectZ();
  if (!stable.saved) { stable.saved = true; addMeasurement(kg, stable.z); }
  renderSet();
};
$('unit').onchange = e => { S.cfg.unit = e.target.value; save(); render(); };
$('useZ').onchange = e => { S.cfg.useZ = e.target.value; save(); render(); };
$('btRecal').onclick = () => { S.cfg.map = null; S.cfg.zmap = null; save(); renderSet(); $('calibCard').hidden = false; go('home'); toast('Collega la bilancia e sali per ricalibrare'); };
$('btForget').onclick = () => { S.cfg.map = null; S.cfg.zmap = null; S.cfg.devName = ''; save(); try { dev && dev.gatt.disconnect(); } catch (e) {} dev = null; renderSet(); toast('Bilancia dimenticata'); };
$('btAddProf').onclick = () => editProfile(null, false);
$('btAddBaby').onclick = () => S.profiles.some(p => !p.baby) ? editProfile(null, true) : toast('Crea prima un profilo adulto');
$('btCsv').onclick = () => download('misurazioni.csv', '﻿' + csv(), 'text/csv');
$('btJson').onclick = () => download('bilancia-backup.json', JSON.stringify(S, null, 1), 'application/json');
$('fileIn').onchange = async e => {
  const f = e.target.files[0]; if (!f) return;
  try { const d = JSON.parse(await f.text()); if (!Array.isArray(d.profiles) || !Array.isArray(d.ms)) throw 0; S = d; S.cfg = Object.assign(blank().cfg, S.cfg || {}); save(); render(); toast('Backup ripristinato'); }
  catch (err) { toast('File non valido'); }
  e.target.value = '';
};
$('btCopyLog').onclick = async () => { try { await navigator.clipboard.writeText(logLines.join('\n') || '(vuoto)'); toast('Registro copiato'); } catch (e) { toast('Copia non riuscita: seleziona il testo a mano'); } };
$('btClearLog').onclick = () => { logLines = []; $('log').textContent = '—'; };

if ('serviceWorker' in navigator && location.protocol === 'https:') navigator.serviceWorker.register('sw.js').catch(() => {});
render();
}
