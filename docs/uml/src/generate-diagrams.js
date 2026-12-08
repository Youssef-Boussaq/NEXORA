'use strict';
/*
 * Generates the NEXORA UML diagrams as SVG files in docs/uml/svg/.
 * Run: node docs/uml/src/generate-diagrams.js
 * Then render PNG screenshots + PDF with docs/uml/src/build-pdf.ps1.
 */
const fs = require('fs');
const path = require('path');

const OUT_DIR = path.resolve(__dirname, '..', 'svg');
fs.mkdirSync(OUT_DIR, { recursive: true });

const warnings = [];
const esc = (s) => String(s)
  .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

function fits(text, width, where, size = 12) {
  const est = String(text).length * 6.7 * (size / 12);
  if (est > width) warnings.push(`${where}: "${text}" ~${Math.round(est)}px > ${Math.round(width)}px`);
}

function tx(x, y, s, o = {}) {
  const a = o.a || 'start';
  const cls = o.c ? ` class="${o.c}"` : '';
  const rot = o.rot ? ` transform="rotate(${o.rot} ${x} ${y})"` : '';
  return `<text x="${x}" y="${y}" text-anchor="${a}"${cls}${rot}>${esc(s)}</text>`;
}

const HDR = { done: '#dcfce7', planned: '#e0e7ff', enum: '#fef9c3', ext: '#f1f5f9' };
const PKG = {
  done: { fill: '#f0fdf4', stroke: '#15803d' },
  planned: { fill: '#f8fafc', stroke: '#64748b' },
  none: { fill: 'none', stroke: '#334155' },
};

const STYLE = `<style>
text{font-family:'Segoe UI',Arial,sans-serif;font-size:12px;fill:#0f172a}
.b{font-weight:700}.i{font-style:italic}.s{font-size:11px}.st{font-size:10.5px;fill:#475569}
.u{text-decoration:underline}.g{font-size:11px;fill:#1e293b;font-style:italic}
.h{paint-order:stroke;stroke:#fff;stroke-width:4px;stroke-linejoin:round}
.box{fill:#fff;stroke:#334155;stroke-width:1.3}
.edge{stroke:#334155;stroke-width:1.3}
.line{stroke:#334155;stroke-width:1.3;fill:none}
.dash{stroke-dasharray:6 4}
</style>`;

const DEFS = `<defs>
<marker id="open" viewBox="0 0 10 10" refX="10" refY="5" markerWidth="10" markerHeight="10" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10" fill="none" stroke="#334155" stroke-width="1.3"/></marker>
<marker id="filled" viewBox="0 0 10 10" refX="10" refY="5" markerWidth="10" markerHeight="10" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="#334155"/></marker>
<marker id="tri" viewBox="0 0 14 14" refX="14" refY="7" markerWidth="14" markerHeight="14" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M0,0 L14,7 L0,14 z" fill="#fff" stroke="#334155" stroke-width="1.2"/></marker>
<marker id="diamond" viewBox="0 0 18 10" refX="18" refY="5" markerWidth="18" markerHeight="10" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M0,5 L9,0 L18,5 L9,10 z" fill="#334155"/></marker>
</defs>`;

function doc(w, h, kind, name, body) {
  const label = `${kind} ${name}`;
  const lw = Math.round(label.length * 7.2 + 26);
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">
${STYLE}${DEFS}
<rect width="${w}" height="${h}" fill="#ffffff"/>
<rect x="6" y="6" width="${w - 12}" height="${h - 12}" fill="none" stroke="#1e293b" stroke-width="1.5"/>
<path d="M6,6 H${6 + lw} V22 L${lw - 4},32 H6 Z" fill="#f1f5f9" stroke="#1e293b" stroke-width="1.5"/>
${tx(14, 24, label, { c: 'b' })}
${body}
</svg>`;
}

function ln(pts, o = {}) {
  const d = 'M' + pts.map((p) => p.join(',')).join(' L');
  return `<path d="${d}" class="line${o.dash ? ' dash' : ''}"${o.end ? ` marker-end="url(#${o.end})"` : ''}${o.start ? ` marker-start="url(#${o.start})"` : ''}/>`;
}

function cls(o) {
  const { x, y, w, name, stereo, status = 'planned', italic = false } = o;
  const attrs = o.attrs === undefined ? [] : o.attrs;
  const methods = o.methods;
  const hh = stereo ? 38 : 26;
  const ac = attrs === null ? 0 : (attrs.length ? attrs.length * 15 + 10 : 10);
  const mc = methods === undefined ? 0 : (methods.length ? methods.length * 15 + 10 : 10);
  const h = hh + ac + mc;
  const p = [];
  p.push(`<rect x="${x}" y="${y}" width="${w}" height="${h}" class="box"/>`);
  p.push(`<rect x="${x}" y="${y}" width="${w}" height="${hh}" fill="${HDR[status]}" class="edge"/>`);
  if (stereo) {
    p.push(tx(x + w / 2, y + 15, `«${stereo}»`, { a: 'middle', c: 'st' }));
    p.push(tx(x + w / 2, y + 31, name, { a: 'middle', c: italic ? 'b i' : 'b' }));
  } else {
    p.push(tx(x + w / 2, y + 18, name, { a: 'middle', c: italic ? 'b i' : 'b' }));
  }
  fits(name, w - 10, name);
  const row = (s, yy) => {
    const u = s.startsWith('_');
    const str = u ? s.slice(1) : s;
    fits(str, w - 12, name, 11);
    return tx(x + 7, yy, str, { c: u ? 's u' : 's' });
  };
  let cy = y + hh;
  if (attrs !== null) {
    attrs.forEach((s, i) => p.push(row(s, cy + 17 + i * 15)));
    cy += ac;
  }
  if (methods !== undefined) {
    p.push(`<line x1="${x}" y1="${cy}" x2="${x + w}" y2="${cy}" class="edge"/>`);
    methods.forEach((s, i) => p.push(row(s, cy + 17 + i * 15)));
  }
  return { svg: p.join(''), h };
}

function note(x, y, w, lines) {
  const h = lines.length * 15 + 12;
  lines.forEach((s) => fits(s, w - 14, 'note', 11));
  return `<path d="M${x},${y} H${x + w - 12} L${x + w},${y + 12} V${y + h} H${x} Z" fill="#fefce8" stroke="#a16207" stroke-width="1.1"/>`
    + `<path d="M${x + w - 12},${y} V${y + 12} H${x + w}" fill="none" stroke="#a16207" stroke-width="1.1"/>`
    + lines.map((s, i) => tx(x + 8, y + 18 + i * 15, s, { c: 's' })).join('');
}

function pkg(x, y, w, h, name, status = 'planned', lines = []) {
  const c = PKG[status];
  const tw = Math.round(name.length * 7 + 18);
  return `<rect x="${x}" y="${y}" width="${tw}" height="18" fill="${c.fill === 'none' ? '#fff' : c.fill}" stroke="${c.stroke}" stroke-width="1.3"/>`
    + `<rect x="${x}" y="${y + 18}" width="${w}" height="${h - 18}" fill="${c.fill}" stroke="${c.stroke}" stroke-width="1.3"/>`
    + tx(x + 8, y + 13, name, { c: 'b s' })
    + lines.map((s, i) => { fits(s, w - 16, name, 11); return tx(x + 10, y + 40 + i * 16, s, { c: 's' }); }).join('');
}

function box(x, y, w, h, title, lines = [], status = 'planned') {
  const c = PKG[status];
  fits(title, w - 10, title);
  return `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="4" fill="${c.fill === 'none' ? '#fff' : '#fff'}" stroke="${c.stroke}" stroke-width="1.3"/>`
    + `<rect x="${x}" y="${y}" width="${w}" height="20" rx="4" fill="${status === 'done' ? HDR.done : HDR.planned}" stroke="${c.stroke}" stroke-width="1.3"/>`
    + tx(x + w / 2, y + 14, title, { a: 'middle', c: 'b s' })
    + lines.map((s, i) => { fits(s, w - 10, title, 11); return tx(x + w / 2, y + 36 + i * 15, s, { a: 'middle', c: 's' }); }).join('');
}

function legend(x, y) {
  return `<rect x="${x}" y="${y}" width="14" height="12" fill="${HDR.done}" stroke="#15803d"/>`
    + tx(x + 20, y + 10, 'implemented', { c: 's' })
    + `<rect x="${x + 160}" y="${y}" width="14" height="12" fill="${HDR.planned}" stroke="#64748b"/>`
    + tx(x + 180, y + 10, 'planned', { c: 's' });
}

/* ------------------------------------------------------------------ 1. Use cases */
function useCases() {
  const W = 1000, H = 775;
  const p = [];
  const uc = (cx, cy, label) => {
    fits(label, 222, 'usecase', 11);
    return `<ellipse cx="${cx}" cy="${cy}" rx="118" ry="15" fill="#fff" stroke="#334155" stroke-width="1.3"/>` + tx(cx, cy + 4, label, { a: 'middle', c: 's' });
  };
  const actor = (x, y, lines) => `<circle cx="${x}" cy="${y}" r="12" fill="#fff" stroke="#334155" stroke-width="1.5"/>`
    + ln([[x, y + 12], [x, y + 50]]) + ln([[x - 22, y + 25], [x + 22, y + 25]])
    + ln([[x, y + 50], [x - 18, y + 78]]) + ln([[x, y + 50], [x + 18, y + 78]])
    + lines.map((s, i) => tx(x, y + 96 + i * 14, s, { a: 'middle', c: i ? 'st' : 'b s' })).join('');
  const group = (x, y, w, h, name) => `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="8" fill="#f8fafc" stroke="#94a3b8" stroke-dasharray="4 3"/>` + tx(x + 10, y + 18, name, { c: 'b s' });

  p.push(`<rect x="150" y="45" width="700" height="710" fill="none" stroke="#1e293b" stroke-width="1.5"/>`);
  p.push(tx(500, 63, 'NEXORA (Android app, offline-first)', { a: 'middle', c: 'b' }));
  p.push(group(170, 75, 310, 300, 'Dashboard'));
  p.push(group(520, 75, 310, 300, 'Tasks & Daily Planner'));
  p.push(group(170, 395, 310, 345, 'Habits Tracker'));
  p.push(group(520, 395, 310, 345, 'Finance Tracker'));

  ['View today\'s overview', 'See task & habit progress', 'See finance overview', 'See upcoming tasks', 'Use quick actions', 'Set up profile (first launch)']
    .forEach((s, i) => p.push(uc(325, 115 + i * 42, s)));
  ['Create / edit task', 'Complete / reopen task', 'Delete task (confirm)', 'Plan day: filter & sort', 'View task statistics', 'Set reminder', 'Send reminder notification']
    .forEach((s, i) => p.push(uc(675, 112 + i * 38, s)));
  ['Create / edit habit', 'Mark done / undo today', 'Archive / restore habit', 'View streaks & statistics', 'View weekly / monthly calendar', 'Delete habit (confirm)']
    .forEach((s, i) => p.push(uc(325, 440 + i * 44, s)));
  ['Add income / expense', 'Edit / delete transaction', 'View balance & monthly summary', 'Set monthly / category budget', 'View reports & charts', 'Track spending vs budget', 'Send budget alert']
    .forEach((s, i) => p.push(uc(675, 438 + i * 42, s)));

  // «extend»: Set reminder extends Create / edit task
  p.push(`<path d="M793,302 C 816,302 816,112 793,112" class="line dash" marker-end="url(#open)"/>`);
  p.push(tx(822, 207, '«extend»', { a: 'middle', c: 'st', rot: -90 }));

  p.push(actor(70, 365, ['User']));
  p.push(actor(930, 410, ['Android system', '(alarms, notifications)']));
  // User associations (to each module)
  p.push(ln([[92, 395], [170, 225]]));
  p.push(ln([[92, 400], [170, 567]]));
  p.push(ln([[92, 397], [160, 385], [500, 385], [500, 225], [520, 225]]));
  p.push(ln([[500, 385], [500, 567], [520, 567]]));
  // System associations
  p.push(ln([[908, 440], [793, 340]]));
  p.push(ln([[908, 448], [793, 690]]));
  return doc(W, H, 'uc', 'NEXORA use cases', p.join('\n'));
}

/* ------------------------------------------------------------------ 2. Architecture / packages */
function architecture() {
  const W = 1000, H = 790;
  const p = [];
  p.push(pkg(20, 45, 960, 625, 'com.nexora.app', 'none'));
  p.push(pkg(40, 85, 210, 80, 'app (root)', 'done', ['NexoraApp (Application)', 'MainActivity (single activity)']));
  p.push(pkg(380, 85, 240, 80, 'feature.dashboard', 'done', ['ui: DashboardFragment,', 'DashboardViewModel, UiState']));
  p.push(pkg(750, 85, 210, 80, 'di', 'done', ['AppContainer (manual DI)']));
  p.push(legend(700, 182));

  const feats = [
    { n: 'feature.tasks', d: ['TaskRules', 'TaskValidator', 'ListBuilder', 'StatsCalculator'], data: ['Entity', 'Dao', 'Repository'], s: 'done', allDone: true },
    { n: 'feature.habits', d: ['HabitSchedule', 'StreakCalculator', 'HabitStats'], data: ['Entity', 'Dao', 'Repository'], s: 'done', allDone: true },
    { n: 'feature.finance', d: ['BudgetEvaluator', 'FinanceCalc', 'TxValidator'], data: ['Entity', 'Dao', 'Repository'], s: 'done', allDone: true },
    { n: 'feature.settings', d: ['ProfileValidator'], data: ['Entity', 'Dao', 'Repository'], s: 'done', allDone: true },
  ];
  feats.forEach((f, i) => {
    const x = 40 + i * 235, y = 210;
    const st = f.allDone ? 'done' : 'planned';
    p.push(pkg(x, y, 215, 235, f.n, f.s));
    p.push(box(x + 10, y + 32, 195, 62, 'ui', ['Fragments, XML layouts', 'ViewModels + UiState'], st));
    p.push(box(x + 10, y + 115, 110, 110, 'domain', f.d, st));
    p.push(box(x + 128, y + 115, 77, 110, 'data', f.data, f.dataDone || f.allDone ? 'done' : 'planned'));
    p.push(ln([[x + 65, y + 94], [x + 65, y + 115]], { dash: true, end: 'open' }));
    p.push(ln([[x + 166, y + 94], [x + 166, y + 115]], { dash: true, end: 'open' }));
    p.push(ln([[x + 166, y + 225], [x + 166, 485]], { dash: true, end: 'open' }));
  });
  // dashboard uses tasks/habits/finance
  p.push(ln([[440, 165], [180, 228]], { dash: true, end: 'open' }));
  p.push(ln([[500, 165], [420, 228]], { dash: true, end: 'open' }));
  p.push(ln([[560, 165], [650, 228]], { dash: true, end: 'open' }));
  p.push(tx(300, 190, '«use»', { a: 'middle', c: 'st' }));
  p.push(tx(448, 198, '«use»', { a: 'end', c: 'st h' }));
  p.push(tx(618, 190, '«use»', { a: 'middle', c: 'st' }));

  p.push(pkg(40, 485, 920, 165, 'core', 'none'));
  const core = [
    ['database', ['NexoraDatabase', '(Room, v4)'], 'done'],
    ['time', ['Clock', 'DeviceClock', 'TodayLiveData'], 'done'],
    ['money', ['Money', 'CurrencyCode', 'MoneyParser', 'MoneyFormatter'], 'done'],
    ['concurrency', ['AppExecutors'], 'done'],
    ['common', ['Result', 'Event'], 'done'],
    ['notification', ['Channels', 'NotifHelper', 'AlarmScheduler', 'Receivers'], 'done'],
    ['work', ['Reschedule-', 'Reminders-', 'Worker'], 'done'],
    ['ui.components', ['StatTileView', 'EmptyState', 'BarChartView'], 'done'],
  ];
  core.forEach((c, i) => p.push(box(52 + i * 112, 520, 104, 115, c[0], c[1], c[2])));

  const libs = [['Room / SQLite', ''], ['Lifecycle', 'ViewModel · LiveData'], ['Navigation', 'fragments + bottom nav'], ['WorkManager', 'background jobs'], ['Material 3', 'XML components']];
  libs.forEach((l, i) => {
    const x = 40 + i * 187, y = 700;
    p.push(`<rect x="${x}" y="${y}" width="170" height="56" fill="${HDR.ext}" stroke="#334155" stroke-width="1.3"/>`);
    p.push(tx(x + 85, y + 15, '«library»', { a: 'middle', c: 'st' }));
    p.push(tx(x + 85, y + 31, l[0], { a: 'middle', c: 'b s' }));
    if (l[1]) p.push(tx(x + 85, y + 46, l[1], { a: 'middle', c: 'st' }));
  });
  p.push(ln([[104, 635], [125, 700]], { dash: true, end: 'open' }));
  return doc(W, H, 'pkg', 'Architecture & packages', p.join('\n'));
}

/* ------------------------------------------------------------------ 3. Core classes (implemented) */
function coreClasses() {
  const W = 1120, H = 850;
  const p = [];
  const add = (o) => { const c = cls(o); p.push(c.svg); return c; };
  add({ x: 40, y: 60, w: 150, name: 'Application', stereo: 'android', attrs: null, status: 'ext' });
  add({ x: 40, y: 150, w: 230, name: 'NexoraApp', status: 'done', attrs: ['- container: AppContainer'], methods: ['+ onCreate(): void', '+ getContainer(): AppContainer', '_+ container(ctx): AppContainer'] });
  add({ x: 330, y: 150, w: 250, name: 'AppContainer', status: 'done', attrs: ['- clock: Clock', '- executors: AppExecutors', '- database: NexoraDatabase', '- today: TodayLiveData'], methods: ['+ clock(): Clock', '+ executors(): AppExecutors', '+ database(): NexoraDatabase', '+ today(): TodayLiveData'] });
  add({ x: 660, y: 60, w: 170, name: 'RoomDatabase', stereo: 'androidx', attrs: null, status: 'ext' });
  add({ x: 650, y: 150, w: 240, name: 'NexoraDatabase', stereo: 'Room @Database', italic: true, status: 'done', attrs: ['+ FILE_NAME: String = "nexora.db"'], methods: ['+ userProfileDao(): UserProfileDao', '_+ create(ctx): NexoraDatabase'] });
  add({ x: 920, y: 150, w: 185, name: 'UserProfileDao', stereo: 'Room @Dao', status: 'done', attrs: null, methods: ['+ observe(): LiveData<…>', '+ get(): UserProfileEntity', '+ upsert(profile): void'] });
  add({ x: 920, y: 300, w: 185, name: 'UserProfileEntity', stereo: 'Room @Entity', status: 'done', attrs: ['+ id: int = 1', '+ displayName: String', '+ defaultCurrency: String', '+ openingBalanceMinor: long', '+ themeMode: String', '+ createdAt: long', '+ updatedAt: long'] });
  add({ x: 40, y: 380, w: 210, name: 'Clock', stereo: 'interface', status: 'done', attrs: null, methods: ['+ nowMillis(): long', '+ zone(): ZoneId', '+ today(): LocalDate {default}'] });
  add({ x: 40, y: 540, w: 210, name: 'DeviceClock', status: 'done', attrs: null, methods: ['+ nowMillis(): long', '+ zone(): ZoneId'] });
  add({ x: 330, y: 420, w: 250, name: 'TodayLiveData', status: 'done', attrs: ['- appContext: Context', '- clock: Clock', '- mainHandler: Handler'], methods: ['# onActive(): void', '# onInactive(): void', '- refresh(): void', '- scheduleMidnightTick(): void'] });
  add({ x: 650, y: 290, w: 240, name: 'AppExecutors', status: 'done', attrs: ['- diskIO: ExecutorService', '- mainThread: Executor'], methods: ['+ diskIO(): ExecutorService', '+ mainThread(): Executor'] });
  add({ x: 650, y: 440, w: 170, name: 'LiveData<LocalDate>', stereo: 'androidx', attrs: null, status: 'ext' });
  add({ x: 40, y: 660, w: 220, name: 'CurrencyCode', stereo: 'enumeration', status: 'enum', attrs: ['MAD (fractionDigits = 2)'], methods: ['+ code(): String', '+ fractionDigits(): int', '_+ fromCode(String): CurrencyCode'] });
  add({ x: 330, y: 640, w: 250, name: 'Money', status: 'done', attrs: ['- minorUnits: long', '- currency: CurrencyCode'], methods: ['_+ ofMinor(long, CurrencyCode): Money', '+ plus(Money): Money', '+ minus(Money): Money', '+ negate(): Money', '+ toBigDecimal(): BigDecimal', '+ compareTo(Money): int'] });
  add({ x: 650, y: 620, w: 250, name: 'MoneyParser', status: 'done', attrs: ['_+ MAX_MINOR_UNITS: long'], methods: ['_+ parse(String, CurrencyCode): Result'] });
  add({ x: 650, y: 740, w: 250, name: 'MoneyFormatter', status: 'done', attrs: ['- locale: Locale'], methods: ['+ format(Money): String', '+ formatSigned(Money): String'] });
  add({ x: 930, y: 520, w: 175, name: 'Result<T>', status: 'done', attrs: ['- value: T', '- error: Throwable'], methods: ['_+ success(T): Result<T>', '_+ failure(Throwable)', '+ isSuccess(): boolean'] });
  add({ x: 930, y: 690, w: 175, name: 'Event<T>', status: 'done', attrs: ['- content: T', '- handled: boolean'], methods: ['+ getContentIfNotHandled()', '+ peekContent(): T'] });

  p.push(ln([[115, 150], [115, 98]], { end: 'tri' }));
  p.push(ln([[270, 200], [330, 200]], { start: 'diamond', end: 'open' }));
  p.push(ln([[580, 200], [650, 200]], { start: 'diamond', end: 'open' }));
  p.push(ln([[745, 150], [745, 98]], { end: 'tri' }));
  p.push(ln([[890, 200], [920, 200]], { end: 'open' }));
  p.push(ln([[1012, 243], [1012, 300]], { dash: true, end: 'open' }));
  p.push(tx(1018, 276, '«use»', { c: 'st' }));
  p.push(ln([[360, 316], [360, 350], [180, 350], [180, 380]], { start: 'diamond', end: 'open' }));
  p.push(ln([[455, 316], [455, 420]], { start: 'diamond', end: 'open' }));
  p.push(ln([[580, 300], [615, 300], [615, 340], [650, 340]], { start: 'diamond', end: 'open' }));
  p.push(ln([[145, 540], [145, 473]], { dash: true, end: 'tri' }));
  p.push(ln([[330, 450], [250, 450]], { end: 'open' }));
  p.push(ln([[580, 460], [650, 460]], { end: 'tri' }));
  p.push(ln([[330, 700], [260, 700]], { end: 'open' }));
  p.push(ln([[650, 660], [580, 660]], { dash: true, end: 'open' }));
  p.push(tx(615, 654, '«create»', { a: 'middle', c: 'st' }));
  p.push(ln([[650, 780], [580, 780]], { dash: true, end: 'open' }));
  p.push(tx(615, 774, '«use»', { a: 'middle', c: 'st' }));
  p.push(note(40, 793, 260, ['Green: implemented in Phase 1', 'Grey: Android / AndroidX framework']));
  return doc(W, H, 'class', 'Core foundation (implemented)', p.join('\n'));
}

/* ------------------------------------------------------------------ 4. Domain model */
function domainModel() {
  const W = 1280, H = 820;
  const p = [];
  const add = (o) => { const c = cls(o); p.push(c.svg); return c; };
  add({ x: 30, y: 50, w: 250, name: 'TaskCategory', stereo: 'entity', status: 'done', attrs: ['id: long', 'name: String', 'iconKey: String', 'colorKey: String', 'isDefault: boolean', 'sortOrder: int'] });
  add({ x: 30, y: 240, w: 250, name: 'Task', stereo: 'entity', status: 'done', attrs: ['id: long', 'uuid: String', 'title: String', 'description: String', 'priority: TaskPriority', 'status: TaskStatus', 'categoryId: long', 'dueDate: int (epochDay)', 'startTime: int (minutes)', 'reminderAt: long (millis)', 'completedAt: long', 'createdAt, updatedAt: long'] });
  add({ x: 30, y: 520, w: 120, name: 'TaskPriority', stereo: 'enumeration', status: 'enum', attrs: ['LOW', 'MEDIUM', 'HIGH', 'URGENT'] });
  add({ x: 160, y: 520, w: 130, name: 'TaskStatus', stereo: 'enumeration', status: 'enum', attrs: ['PENDING', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'] });
  add({ x: 360, y: 50, w: 250, name: 'Habit', stereo: 'entity', status: 'done', attrs: ['id: long', 'uuid: String', 'name: String', 'description: String', 'category: HabitCategory', 'frequencyType: HabitFrequency', 'daysOfWeekMask: int (Mon=1…Sun=64)', 'intervalDays: int', 'targetCount: int', 'targetUnit: String', 'startDate: int (epochDay)', 'isArchived: boolean', 'createdAt, updatedAt: long'] });
  add({ x: 360, y: 370, w: 180, name: 'HabitCompletion', stereo: 'entity', status: 'done', attrs: ['id: long', 'habitId: long', 'date: int (epochDay)', 'count: int', 'completedAt: long'] });
  add({ x: 360, y: 530, w: 250, name: 'HabitFrequency', stereo: 'enumeration', status: 'enum', attrs: ['DAILY', 'WEEKLY_DAYS', 'INTERVAL (every N days)'] });
  add({ x: 690, y: 50, w: 260, name: 'FinanceCategory', stereo: 'entity', status: 'done', attrs: ['id: long', 'name: String', 'type: TransactionType', 'iconKey: String', 'colorKey: String', 'isDefault: boolean'] });
  add({ x: 690, y: 240, w: 260, name: 'FinanceTransaction', stereo: 'entity', status: 'done', attrs: ['id: long', 'uuid: String', 'type: TransactionType', 'amountMinor: long (centimes)', 'currency: String = "MAD"', 'categoryId: long', 'date: int (epochDay)', 'note: String', 'createdAt, updatedAt: long'] });
  add({ x: 690, y: 480, w: 160, name: 'TransactionType', stereo: 'enumeration', status: 'enum', attrs: ['INCOME', 'EXPENSE'] });
  add({ x: 1010, y: 50, w: 240, name: 'Budget', stereo: 'entity', status: 'done', attrs: ['id: long', 'month: int (yyyymm)', 'categoryId: long (0 = overall)', 'limitMinor: long', 'lastAlertLevel: int'] });
  add({ x: 1010, y: 240, w: 240, name: 'UserProfile', stereo: 'entity', status: 'done', attrs: ['id: int = 1', 'displayName: String', 'defaultCurrency: String', 'openingBalanceMinor: long', 'themeMode: String', 'createdAt: long', 'updatedAt: long'] });

  p.push(ln([[155, 188], [155, 240]]));
  p.push(tx(162, 203, '1', { c: 's' })); p.push(tx(162, 234, '0..*', { c: 's' }));
  p.push(ln([[90, 468], [90, 520]], { end: 'open' }));
  p.push(ln([[225, 468], [225, 520]], { end: 'open' }));
  p.push(ln([[450, 293], [450, 370]], { start: 'diamond' }));
  p.push(tx(457, 322, '1', { c: 's' })); p.push(tx(457, 364, '0..*', { c: 's' }));
  p.push(tx(470, 345, '{unique habitId + date}', { c: 'st' }));
  p.push(ln([[590, 293], [590, 530]], { end: 'open' }));
  p.push(ln([[820, 188], [820, 240]]));
  p.push(tx(827, 203, '1', { c: 's' })); p.push(tx(827, 234, '0..*', { c: 's' }));
  p.push(ln([[770, 423], [770, 480]], { end: 'open' }));
  p.push(ln([[950, 140], [975, 140], [975, 520], [850, 520]], { end: 'open' }));
  p.push(ln([[1010, 90], [950, 90]], { dash: true }));
  p.push(tx(1004, 84, '0..*', { a: 'end', c: 's' }));
  p.push(tx(956, 104, '0..1', { c: 's' }));

  p.push(note(1010, 420, 240, ['Green header: implemented', 'Blue header: planned', 'Yellow header: enumeration', 'Money = long minor units (MAD)']));

  p.push(pkg(30, 650, 1220, 150, 'domain services (pure Java, unit-tested)', 'planned'));
  const svc = [
    ['TaskRules', ['+ isOverdue(task, today): boolean', '+ completionRate(done, total): int']],
    ['HabitSchedule', ['+ isScheduledOn(habit, date): boolean']],
    ['StreakCalculator', ['+ currentStreak(h, dates, today): int', '+ bestStreak(h, dates): int']],
    ['BudgetEvaluator', ['+ alertLevel(spent, limit): Level', '+ remaining(spent, limit): Money']],
    ['ProductivityCalculator', ['+ score(taskSummary, habitProgress)']],
  ];
  svc.forEach((s, i) => add({ x: 40 + i * 242, y: 685, w: 236, name: s[0], stereo: 'service', status: 'done', attrs: null, methods: s[1] }));
  return doc(W, H, 'class', 'Domain model (MVP)', p.join('\n'));
}

/* ------------------------------------------------------------------ 5. ER diagram */
function erDiagram() {
  const W = 1280, H = 700;
  const p = [];
  const tbl = (x, y, w, name, cols, status = 'planned') => {
    const hh = 26, rh = 18;
    const h = hh + cols.length * rh + 6;
    p.push(`<rect x="${x}" y="${y}" width="${w}" height="${h}" class="box"/>`);
    p.push(`<rect x="${x}" y="${y}" width="${w}" height="${hh}" fill="${HDR[status]}" class="edge"/>`);
    p.push(tx(x + w / 2, y + 18, name, { a: 'middle', c: 'b' }));
    cols.forEach((c, i) => {
      const yy = y + hh + 3 + i * rh;
      if (c[2] === 'PK') p.push(`<rect x="${x + 1}" y="${yy}" width="${w - 2}" height="${rh}" fill="#fef3c7"/>`);
      if (c[2]) p.push(tx(x + 8, yy + 13, c[2], { c: 'st b' }));
      p.push(tx(x + 38, yy + 13, c[0], { c: 's' }));
      p.push(tx(x + w - 8, yy + 13, c[1], { a: 'end', c: 'st' }));
      fits(c[0] + c[1], w - 50, name, 11);
    });
    return h;
  };
  const one = (px, py, dx, dy) => {
    const nx = -dy, ny = dx;
    return [8, 13].map((d) => `<path d="M${px + dx * d + nx * 8},${py + dy * d + ny * 8} L${px + dx * d - nx * 8},${py + dy * d - ny * 8}" class="line"/>`).join('');
  };
  const zeroOne = (px, py, dx, dy) => {
    const nx = -dy, ny = dx;
    return `<path d="M${px + dx * 8 + nx * 8},${py + dy * 8 + ny * 8} L${px + dx * 8 - nx * 8},${py + dy * 8 - ny * 8}" class="line"/>`
      + `<circle cx="${px + dx * 19}" cy="${py + dy * 19}" r="5" fill="#fff" stroke="#334155" stroke-width="1.3"/>`;
  };
  const many = (px, py, dx, dy) => {
    const nx = -dy, ny = dx;
    const bx = px + dx * 14, by = py + dy * 14;
    return `<path d="M${bx},${by} L${px + nx * 8},${py + ny * 8} M${bx},${by} L${px},${py} M${bx},${by} L${px - nx * 8},${py - ny * 8}" class="line"/>`
      + `<circle cx="${px + dx * 20}" cy="${py + dy * 20}" r="5" fill="#fff" stroke="#334155" stroke-width="1.3"/>`;
  };
  const T = 'TEXT', I = 'INTEGER';
  tbl(30, 50, 250, 'task_category', [['id', I, 'PK'], ['name', T, 'UQ'], ['iconKey', T], ['colorKey', T], ['isDefault', I], ['sortOrder', I]], 'done');
  tbl(30, 250, 250, 'task', [['id', I, 'PK'], ['uuid', T, 'UQ'], ['title', T], ['description', T], ['priority', T], ['status', T], ['categoryId', I, 'FK'], ['dueDate', I], ['startTime', I], ['reminderAt', I], ['completedAt', I], ['createdAt', I], ['updatedAt', I]], 'done');
  tbl(350, 50, 250, 'habit', [['id', I, 'PK'], ['uuid', T, 'UQ'], ['name', T], ['description', T], ['category', T], ['frequencyType', T], ['daysOfWeekMask', I], ['intervalDays', I], ['targetCount', I], ['targetUnit', T], ['startDate', I], ['isArchived', I], ['archivedAt', I], ['createdAt', I], ['updatedAt', I]], 'done');
  tbl(350, 430, 250, 'habit_completion', [['id', I, 'PK'], ['habitId', I, 'FK'], ['date', I], ['count', I], ['completedAt', I]], 'done');
  tbl(670, 50, 250, 'finance_category', [['id', I, 'PK'], ['name', T], ['type', T], ['iconKey', T], ['colorKey', T], ['isDefault', I]], 'done');
  tbl(670, 250, 250, 'transactions', [['id', I, 'PK'], ['uuid', T, 'UQ'], ['type', T], ['amountMinor', I], ['currency', T], ['categoryId', I, 'FK'], ['date', I], ['note', T], ['createdAt', I], ['updatedAt', I]], 'done');
  tbl(990, 50, 260, 'budget', [['id', I, 'PK'], ['month', I], ['categoryId', I], ['limitMinor', I], ['lastAlertLevel', I]], 'done');
  tbl(990, 250, 260, 'user_profile', [['id', I, 'PK'], ['displayName', T], ['defaultCurrency', T], ['openingBalanceMinor', I], ['themeMode', T], ['createdAt', I], ['updatedAt', I]], 'done');

  // task_category 1 —< task
  p.push(ln([[155, 190], [155, 250]]) + one(155, 190, 0, 1) + many(155, 250, 0, -1));
  p.push(tx(170, 224, 'categoryId', { c: 'st' }));
  // habit 1 —< habit_completion (cascade)
  p.push(ln([[475, 356], [475, 430]]) + one(475, 356, 0, 1) + many(475, 430, 0, -1));
  p.push(tx(490, 390, 'habitId', { c: 'st' }));
  p.push(tx(490, 404, 'ON DELETE CASCADE', { c: 'st' }));
  // finance_category 1 —< transactions
  p.push(ln([[795, 190], [795, 250]]) + one(795, 190, 0, 1) + many(795, 250, 0, -1));
  p.push(tx(810, 224, 'categoryId', { c: 'st' }));
  // finance_category 0..1 —< budget (logical link, 0 = overall)
  p.push(ln([[920, 110], [990, 110]], { dash: true }) + zeroOne(920, 110, 1, 0) + many(990, 110, -1, 0));
  p.push(tx(955, 132, 'logical', { a: 'middle', c: 'st' }));

  p.push(note(30, 600, 1220, [
    'Indexes: task(dueDate) · task(status, dueDate) · task(categoryId) · habit(isArchived) · transactions(date) · transactions(type, date) · transactions(categoryId, date)',
    'Unique: every uuid · habit_completion(habitId, date) · finance_category(type, name) · budget(month, categoryId) where categoryId 0 = overall monthly budget',
    'Foreign keys: task.categoryId → task_category RESTRICT · habit_completion.habitId → habit CASCADE · transactions.categoryId → finance_category RESTRICT',
    'Types: money = INTEGER minor units (centimes) · dates = INTEGER epochDay · times = minutes of day · instants = epoch millis · enums = TEXT names',
  ]));
  p.push(legend(990, 430));
  return doc(W, H, 'erd', 'Room database schema', p.join('\n'));
}

/* ------------------------------------------------------------------ 6. Sequence: add an expense */
function sequenceAddExpense() {
  const W = 1310, H = 900;
  const p = [];
  const X = (i) => 75 + i * 143;
  const parts = [
    null,
    [':AddTransaction', 'Sheet'],
    [':TransactionEditor', 'ViewModel'],
    [':MoneyParser', ''],
    [':FinanceRepository', ''],
    [':TransactionDao', '(Room)'],
    [':BudgetEvaluator', ''],
    [':Notification', 'Helper'],
    [':Dashboard', 'ViewModel'],
  ];
  const top = 50, bottom = H - 95;
  // user actor
  const ux = X(0);
  p.push(`<circle cx="${ux}" cy="${top + 8}" r="8" fill="#fff" stroke="#334155" stroke-width="1.4"/>`
    + ln([[ux, top + 16], [ux, top + 36]]) + ln([[ux - 13, top + 23], [ux + 13, top + 23]])
    + ln([[ux, top + 36], [ux - 11, top + 52]]) + ln([[ux, top + 36], [ux + 11, top + 52]])
    + tx(ux, top + 66, 'User', { a: 'middle', c: 'b s' }));
  parts.forEach((pt, i) => {
    if (!pt) return;
    const cx = X(i);
    p.push(`<rect x="${cx - 64}" y="${top}" width="128" height="42" fill="${HDR.planned}" stroke="#334155" stroke-width="1.3"/>`);
    if (pt[1]) {
      p.push(tx(cx, top + 18, pt[0], { a: 'middle', c: 's b' }));
      p.push(tx(cx, top + 33, pt[1], { a: 'middle', c: 's b' }));
    } else {
      p.push(tx(cx, top + 25, pt[0], { a: 'middle', c: 's b' }));
    }
    fits(pt[0], 120, 'participant', 11);
  });
  for (let i = 0; i < parts.length; i++) {
    const y1 = i === 0 ? top + 72 : top + 42;
    p.push(ln([[X(i), y1], [X(i), bottom]], { dash: true }));
  }
  const act = (i, y1, y2) => p.push(`<rect x="${X(i) - 5}" y="${y1}" width="10" height="${y2 - y1}" fill="#e2e8f0" stroke="#334155" stroke-width="1.1"/>`);
  act(2, 166, 705); act(4, 345, 670); act(5, 381, 417); act(5, 453, 489); act(3, 202, 238); act(6, 525, 561); act(7, 610, 630); act(8, 760, 815);

  const msg = (a, b, y, label, o = {}) => {
    const right = X(b) > X(a);
    const x1 = X(a) + (right ? 5 : -5) * (o.fromAct === false ? 0 : 1);
    const x2 = X(b) + (right ? -5 : 5);
    p.push(ln([[x1, y], [x2, y]], { dash: !!o.ret, end: o.ret || o.async ? 'open' : 'filled' }));
    p.push(tx((x1 + x2) / 2, y - 5, label, { a: 'middle', c: 's h' }));
    fits(label, Math.abs(x2 - x1) + 20, 'msg', 11);
  };
  const self = (i, y, label) => {
    const x = X(i) + 5;
    p.push(ln([[x, y], [x + 34, y], [x + 34, y + 18], [x + 2, y + 18]], { end: 'filled' }));
    p.push(tx(X(i) - 12, y + 12, label, { a: 'end', c: 's h' }));
  };
  const frag = (x, y, w, h, kind) => {
    p.push(`<rect x="${x}" y="${y}" width="${w}" height="${h}" fill="none" stroke="#1e293b" stroke-width="1.3"/>`);
    p.push(`<path d="M${x},${y} H${x + 44} V${y + 12} L${x + 36},${y + 20} H${x} Z" fill="#f1f5f9" stroke="#1e293b" stroke-width="1.3"/>`);
    p.push(tx(x + 8, y + 15, kind, { c: 'b s' }));
  };

  msg(0, 1, 130, 'fill form, tap Save', { fromAct: false });
  msg(1, 2, 166, 'save(form)', { fromAct: false });
  msg(2, 3, 202, 'parse(text, MAD)');
  msg(3, 2, 238, 'Money | Error', { ret: true });
  frag(150, 255, 1000, 465, 'alt');
  p.push(tx(200, 274, '[amount invalid]', { c: 'g h' }));
  msg(2, 1, 298, 'inline amount error', { ret: true });
  p.push(ln([[150, 314], [1150, 314]], { dash: true }));
  p.push(tx(160, 331, '[amount valid]', { c: 'g h' }));
  msg(2, 4, 345, 'addTransaction(tx)');
  msg(4, 5, 381, 'insert(tx)');
  msg(5, 4, 417, 'rowId', { ret: true });
  msg(4, 5, 453, 'sumExpenses(cat)');
  msg(5, 4, 489, 'spent', { ret: true });
  msg(4, 6, 525, 'alertLevel(spent, limit)');
  msg(6, 4, 561, 'level', { ret: true });
  frag(600, 575, 530, 70, 'opt');
  p.push(tx(690, 600, '[level > budget.lastAlertLevel]', { c: 'g h' }));
  msg(4, 7, 625, 'postBudgetAlert(level)');
  msg(4, 2, 665, 'Result.success', { ret: true });
  msg(2, 1, 701, 'close + "Saved"', { ret: true });
  msg(5, 8, 760, 'LiveData emits new summary', { async: true, fromAct: false });
  self(8, 782, 'build DashboardUiState');

  p.push(note(470, 830, 330, ['Repository work runs on AppExecutors.diskIO;', 'results return through the main-thread executor.']));
  p.push(note(900, 830, 330, ['Dashboard and Finance screens observe Room', 'LiveData, so they refresh automatically.']));
  return doc(W, H, 'sd', 'Add an expense', p.join('\n'));
}

/* ------------------------------------------------------------------ 7. State machine: Task */
function taskStates() {
  const W = 1000, H = 560;
  const p = [];
  const state = (x, y, w, h, name, internal) => {
    p.push(`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="14" fill="#fff" stroke="#334155" stroke-width="1.4"/>`);
    p.push(tx(x + w / 2, y + (internal ? 22 : 34), name, { a: 'middle', c: 'b' }));
    if (internal) {
      p.push(`<line x1="${x}" y1="${y + 30}" x2="${x + w}" y2="${y + 30}" class="edge"/>`);
      p.push(tx(x + w / 2, y + 47, internal, { a: 'middle', c: 'st' }));
      fits(internal, w - 10, name, 10.5);
    }
  };
  p.push(`<rect x="130" y="60" width="850" height="370" rx="18" fill="#f8fafc" stroke="#334155" stroke-width="1.4"/>`);
  p.push(tx(146, 80, 'Task (saved)', { c: 'b s' }));
  p.push(`<circle cx="70" cy="228" r="9" fill="#1e293b"/>`);
  p.push(ln([[79, 228], [160, 228]], { end: 'open' }));
  p.push(tx(84, 218, 'create', { c: 's' }));
  p.push(tx(84, 248, '[title valid]', { c: 'g h' }));

  state(160, 198, 170, 60, 'Pending', 'entry / schedule reminder');
  state(470, 90, 170, 56, 'In Progress');
  state(780, 198, 170, 60, 'Completed', 'entry / cancel reminder');
  state(470, 320, 170, 60, 'Cancelled', 'entry / cancel reminder');

  p.push(ln([[300, 198], [470, 128]], { end: 'open' }));
  p.push(tx(365, 150, 'start', { a: 'middle', c: 's' }));
  p.push(ln([[640, 128], [820, 198]], { end: 'open' }));
  p.push(tx(748, 150, 'complete', { a: 'middle', c: 's' }));
  p.push(ln([[330, 220], [780, 220]], { end: 'open' }));
  p.push(tx(455, 213, 'complete / completedAt = now', { a: 'middle', c: 's h' }));
  p.push(ln([[780, 240], [330, 240]], { end: 'open' }));
  p.push(tx(455, 256, 'reopen / completedAt = null', { a: 'middle', c: 's h' }));
  p.push(ln([[290, 258], [470, 335]], { end: 'open' }));
  p.push(tx(398, 284, 'cancel', { a: 'middle', c: 's' }));
  p.push(ln([[620, 146], [620, 320]], { end: 'open' }));
  p.push(tx(628, 300, 'cancel', { c: 's' }));
  p.push(ln([[470, 368], [240, 258]], { end: 'open' }));
  p.push(tx(318, 334, 'restore', { a: 'middle', c: 's' }));

  p.push(ln([[555, 430], [555, 489]], { end: 'open' }));
  p.push(tx(563, 458, 'delete [user confirms]', { c: 's' }));
  p.push(`<circle cx="555" cy="501" r="11" fill="#fff" stroke="#1e293b" stroke-width="1.5"/><circle cx="555" cy="501" r="7" fill="#1e293b"/>`);
  p.push(note(150, 445, 330, ['Overdue is not a state: it is derived when', 'status ∈ {Pending, In Progress} and', 'dueDate < today (TaskRules.isOverdue).']));
  return doc(W, H, 'stm', 'Task status', p.join('\n'));
}

/* ------------------------------------------------------------------ 8. Activity: mark habit done */
function habitActivity() {
  const W = 900, H = 810;
  const p = [];
  const action = (x, y, w, h, lines) => {
    p.push(`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="14" fill="#fff" stroke="#334155" stroke-width="1.4"/>`);
    const y0 = y + h / 2 + 4 - (lines.length - 1) * 7.5;
    lines.forEach((s, i) => { fits(s, w - 14, 'action', 11); p.push(tx(x + w / 2, y0 + i * 15, s, { a: 'middle', c: 's' })); });
  };
  const decision = (cx, cy) => p.push(`<path d="M${cx},${cy - 22} L${cx + 22},${cy} L${cx},${cy + 22} L${cx - 22},${cy} Z" fill="#fff" stroke="#334155" stroke-width="1.4"/>`);
  const bar = (x, y, w) => p.push(`<rect x="${x}" y="${y}" width="${w}" height="5" fill="#1e293b"/>`);
  const guard = (x, y, s) => p.push(tx(x, y, s, { c: 'g' }));

  p.push(`<circle cx="330" cy="60" r="9" fill="#1e293b"/>`);
  p.push(ln([[330, 69], [330, 90]], { end: 'open' }));
  action(230, 90, 200, 40, ['Tap check on habit card']);
  p.push(ln([[330, 130], [330, 148]], { end: 'open' }));
  decision(330, 170);
  p.push(tx(300, 174, 'scheduled today?', { a: 'end', c: 'st' }));
  p.push(ln([[352, 170], [470, 170]], { end: 'open' })); guard(392, 163, '[no]');
  action(470, 150, 230, 40, ['Show hint:', '"Not scheduled today"']);
  p.push(ln([[585, 190], [585, 226]], { end: 'open' }));
  p.push(`<circle cx="585" cy="235" r="9" fill="#fff" stroke="#1e293b" stroke-width="1.4"/>`
    + ln([[579, 229], [591, 241]]) + ln([[591, 229], [579, 241]]));
  p.push(ln([[330, 192], [330, 228]], { end: 'open' })); guard(338, 214, '[yes]');
  decision(330, 250);
  p.push(tx(360, 245, 'already done today?', { c: 'st' }));
  p.push(ln([[308, 250], [240, 250]], { end: 'open' })); guard(254, 243, '[yes]');
  action(40, 230, 200, 40, ['Delete today\'s completion', '(undo)']);
  p.push(ln([[330, 272], [330, 308]], { end: 'open' })); guard(338, 294, '[no]');
  decision(330, 330);
  p.push(tx(300, 334, 'target > 1?', { a: 'end', c: 'st' }));
  p.push(ln([[352, 330], [470, 330]], { end: 'open' })); guard(392, 323, '[yes]');
  action(470, 310, 230, 40, ['Upsert completion', 'count = count + 1']);
  p.push(ln([[330, 352], [330, 380]], { end: 'open' })); guard(338, 370, '[no]');
  action(230, 380, 200, 40, ['Insert completion (count = 1)']);
  p.push(note(600, 386, 260, ['Unique index (habitId, date) guarantees', 'one record per habit per day, so a', 'double tap can never create duplicates.']));
  p.push(ln([[430, 400], [600, 405]], { dash: true }));

  decision(330, 470);
  p.push(ln([[330, 420], [330, 448]], { end: 'open' }));
  p.push(ln([[585, 350], [585, 470], [352, 470]], { end: 'open' }));
  p.push(ln([[140, 270], [140, 470], [308, 470]], { end: 'open' }));
  p.push(ln([[330, 492], [330, 510]], { end: 'open' }));
  action(200, 510, 260, 40, ['Room notifies LiveData observers']);
  p.push(ln([[330, 550], [330, 580]], { end: 'open' }));
  action(200, 580, 260, 40, ['StreakCalculator recomputes streaks']);
  p.push(ln([[330, 620], [330, 650]], { end: 'open' }));
  bar(170, 650, 320);
  p.push(ln([[210, 655], [210, 675]], { end: 'open' }));
  p.push(ln([[460, 655], [460, 675]], { end: 'open' }));
  action(110, 675, 200, 40, ['Update habit card', '(streak, week dots)']);
  action(355, 675, 210, 40, ['Update Dashboard', 'habit progress ring']);
  p.push(ln([[210, 715], [210, 740]], { end: 'open' }));
  p.push(ln([[460, 715], [460, 740]], { end: 'open' }));
  bar(170, 740, 320);
  p.push(ln([[330, 745], [330, 765]], { end: 'open' }));
  p.push(`<circle cx="330" cy="777" r="11" fill="#fff" stroke="#1e293b" stroke-width="1.5"/><circle cx="330" cy="777" r="7" fill="#1e293b"/>`);
  return doc(W, H, 'act', 'Mark habit done', p.join('\n'));
}

const diagrams = {
  '01-use-cases': useCases,
  '02-architecture': architecture,
  '03-core-classes': coreClasses,
  '04-domain-model': domainModel,
  '05-database-erd': erDiagram,
  '06-sequence-add-expense': sequenceAddExpense,
  '07-state-task': taskStates,
  '08-activity-habit': habitActivity,
};

const sizes = {};
for (const [name, fn] of Object.entries(diagrams)) {
  const svg = fn();
  fs.writeFileSync(path.join(OUT_DIR, `${name}.svg`), svg, 'utf8');
  const m = svg.match(/width="(\d+)" height="(\d+)"/);
  sizes[name] = { width: +m[1], height: +m[2] };
}
fs.writeFileSync(path.join(OUT_DIR, 'sizes.json'), JSON.stringify(sizes, null, 2));
console.log(`Wrote ${Object.keys(diagrams).length} diagrams to ${OUT_DIR}`);
if (warnings.length) {
  console.log('Text-fit warnings:');
  warnings.forEach((w) => console.log('  ' + w));
}
