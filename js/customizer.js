/**
 * Okudum Web — Live Visual Customizer Studio (Colors, Boxes, Positions, Progressive Blur, JSON Share/Import)
 */
import { createDefaultCustomization } from './presets.js';
import { saveCustomization } from './storage.js';

const BOX_DEFS = [
  { key: 'header', label: 'Başlık', cssPrefix: 'header' },
  { key: 'info', label: 'Bilgi', cssPrefix: 'info' },
  { key: 'calendar', label: 'Takvim', cssPrefix: 'calendar' },
  { key: 'groupCards', label: 'Gruplar', cssPrefix: 'group' },
  { key: 'memberCards', label: 'Kişiler', cssPrefix: 'member' },
  { key: 'action', label: 'Okudum', cssPrefix: 'action' }
];

function hexLum(hex) {
  const c = String(hex || '#FFFFFF').replace('#', '');
  const full = c.length === 3 ? c.split('').map((x) => x + x).join('') : c.padEnd(6, '0');
  const r = parseInt(full.slice(0, 2), 16) / 255;
  const g = parseInt(full.slice(2, 4), 16) / 255;
  const b = parseInt(full.slice(4, 6), 16) / 255;
  return 0.2126 * r + 0.7152 * g + 0.722 * b * 0.1;
}

export function resolveIsDark(cfg) {
  if (cfg.themeMode === 'DARK') return true;
  if (cfg.themeMode === 'LIGHT') return false;
  return window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
}

export function applyCustomizationToDom(cfg) {
  const isDark = resolveIsDark(cfg);
  const root = document.documentElement;
  const mode = isDark ? cfg.dark : cfg.light;

  document.body.classList.toggle('theme-dark', isDark);
  document.body.classList.toggle('no-gradient', !cfg.gradientEnabled || Boolean(mode.primaryBg));

  const setOrRemove = (prop, val) => {
    if (val) root.style.setProperty(prop, val);
    else root.style.removeProperty(prop);
  };

  setOrRemove('--canvas-bg', mode.primaryBg);
  setOrRemove('--card-bg', mode.secondaryBg);
  setOrRemove('--primary-text', mode.primaryText);
  setOrRemove('--muted-text', mode.secondaryText);
  setOrRemove('--completed-ring', mode.completedRing);
  setOrRemove('--completed-box', mode.completedBox);

  if (mode.completedBox) {
    const darkBox = hexLum(mode.completedBox) < 0.44;
    root.style.setProperty('--completed-text', darkBox ? '#EBFFF2' : '#0B421F');
  } else {
    root.style.removeProperty('--completed-text');
  }

  let spacing = 10;
  for (const def of BOX_DEFS) {
    const box = mode.boxes?.[def.key] || {};
    if (box.bgColor && def.key !== 'header') {
      root.style.setProperty(`--box-${def.cssPrefix}-bg`, box.bgColor);
    }
    if (box.cornerRadiusDp != null) root.style.setProperty(`--box-${def.cssPrefix}-radius`, `${box.cornerRadiusDp}px`);
    if (box.widthPercent != null) root.style.setProperty(`--box-${def.cssPrefix}-width`, `${box.widthPercent}%`);
    if (box.heightScale != null) root.style.setProperty(`--box-${def.cssPrefix}-scale`, `${(box.heightScale / 100).toFixed(2)}`);
    if (box.offsetY != null) root.style.setProperty(`--box-${def.cssPrefix}-offset`, `${box.offsetY}px`);
    if (def.key === 'groupCards' && box.spacingDp != null) spacing = box.spacingDp;
  }

  root.style.removeProperty('--sheet-bg');
  root.style.removeProperty('--on-card-chip');
  root.style.removeProperty('--on-card-primary');
  root.style.removeProperty('--on-card-muted');

  root.style.setProperty('--box-spacing', `${spacing}px`);
  root.style.setProperty('--blur-length', String(cfg.blurLength ?? 6));
  root.style.setProperty('--blur-strength', String(cfg.blurStrength ?? 5));

  const metaTheme = document.getElementById('meta-theme-color');
  if (metaTheme) {
    metaTheme.setAttribute('content', mode.primaryBg || (isDark ? '#000004' : '#FFF6F5'));
  }
}

export class CustomizerStudioController {
  constructor(drawerRoot, getConfig, onChange, showToast) {
    this.drawerRoot = drawerRoot;
    this.getConfig = getConfig;
    this.onChange = onChange;
    this.showToast = showToast;
    this.activeTab = 'colors';
    this.selectedBox = 'groupCards';
    this.isOpen = false;
  }

  open() {
    this.isOpen = true;
    this.drawerRoot.classList.remove('hidden');
    this.render();
  }

  close() {
    this.isOpen = false;
    this.drawerRoot.classList.add('hidden');
    this.drawerRoot.innerHTML = '';
  }

  update(mutator) {
    const next = structuredClone(this.getConfig());
    mutator(next);
    saveCustomization(next);
    applyCustomizationToDom(next);
    this.onChange(next);
  }

  render() {
    if (!this.isOpen) return;
    const cfg = this.getConfig();
    const isDark = resolveIsDark(cfg);
    const modeKey = isDark ? 'dark' : 'light';
    const mode = cfg[modeKey];
    const box = mode.boxes[this.selectedBox] || mode.boxes.groupCards;

    let tabHtml = '';
    if (this.activeTab === 'colors') {
      tabHtml = `
        <div class="field-label">${isDark ? 'Koyu Mod Renkleri' : 'Açık Mod Renkleri'}</div>
        <div style="display:grid;grid-template-columns:repeat(2,1fr);gap:8px;">
          <label class="toggle-row" style="padding:10px 12px;">
            <span style="font-size:12px;font-weight:700;">İkincil Arkaplan</span>
            <input type="color" data-global-color="secondaryBg" value="${mode.secondaryBg || (isDark ? '#05062A' : '#FFEFEF')}" />
          </label>
          <label class="toggle-row" style="padding:10px 12px;">
            <span style="font-size:12px;font-weight:700;">Dolu Halka</span>
            <input type="color" data-global-color="completedRing" value="${mode.completedRing || '#53E182'}" />
          </label>
          <label class="toggle-row" style="padding:10px 12px;">
            <span style="font-size:12px;font-weight:700;">Okundu Kutusu</span>
            <input type="color" data-global-color="completedBox" value="${mode.completedBox || '#A3FBBD'}" />
          </label>
          <label class="toggle-row" style="padding:10px 12px;">
            <span style="font-size:12px;font-weight:700;">Kutu Rengi (${BOX_DEFS.find((b) => b.key === this.selectedBox)?.label})</span>
            <input type="color" id="box-bg-color-input" value="${box.bgColor || mode.secondaryBg || '#FFF2F2'}" />
          </label>
        </div>
        <div class="chip-wrap">
          ${BOX_DEFS.map((b) => `<button class="filter-chip ${this.selectedBox === b.key ? 'is-active' : ''}" data-pick-box="${b.key}">${b.label}</button>`).join('')}
        </div>
      `;
    } else if (this.activeTab === 'boxes') {
      tabHtml = `
        <div class="chip-wrap">
          ${BOX_DEFS.map((b) => `<button class="filter-chip ${this.selectedBox === b.key ? 'is-active' : ''}" data-pick-box="${b.key}">${b.label}</button>`).join('')}
        </div>
        <div class="slider-row">
          <div class="slider-head"><span>Kutu Eni</span><span>%${box.widthPercent}</span></div>
          <input type="range" data-box-slider="widthPercent" min="70" max="100" value="${box.widthPercent}" />
        </div>
        <div class="slider-row">
          <div class="slider-head"><span>Kutu Boyu</span><span>%${box.heightScale}</span></div>
          <input type="range" data-box-slider="heightScale" min="60" max="160" value="${box.heightScale}" />
        </div>
        <div class="slider-row">
          <div class="slider-head"><span>Kenar Yuvarlaklığı</span><span>${box.cornerRadiusDp}dp</span></div>
          <input type="range" data-box-slider="cornerRadiusDp" min="8" max="48" value="${box.cornerRadiusDp}" />
        </div>
      `;
    } else if (this.activeTab === 'positions') {
      tabHtml = `
        <div class="chip-wrap">
          ${BOX_DEFS.map((b) => `<button class="filter-chip ${this.selectedBox === b.key ? 'is-active' : ''}" data-pick-box="${b.key}">${b.label}</button>`).join('')}
        </div>
        <div class="slider-row">
          <div class="slider-head"><span>Dikey Konum (Y)</span><span>${box.offsetY}px</span></div>
          <input type="range" data-box-slider="offsetY" min="-24" max="24" value="${box.offsetY}" />
        </div>
        <div class="slider-row">
          <div class="slider-head"><span>Kutular Arası Mesafe</span><span>${mode.boxes.groupCards.spacingDp}dp</span></div>
          <input type="range" id="spacing-slider" min="4" max="24" value="${mode.boxes.groupCards.spacingDp}" />
        </div>
      `;
    } else {
      tabHtml = `
        <div class="field-label">Takvim Altı Kademeli Bulanıklık (Progressive Blur)</div>
        <div class="slider-row">
          <div class="slider-head"><span>Blur Uzunluğu</span><span>${cfg.blurLength}</span></div>
          <input type="range" id="blur-len-slider" min="0" max="20" value="${cfg.blurLength}" />
        </div>
        <div class="slider-row">
          <div class="slider-head"><span>Blur Şiddeti</span><span>${cfg.blurStrength}</span></div>
          <input type="range" id="blur-str-slider" min="0" max="15" value="${cfg.blurStrength}" />
        </div>
      `;
    }

    this.drawerRoot.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
        <strong style="font-family:var(--font-display);font-size:17px;">Canlı Görünüm Stüdyosu</strong>
        <div style="display:flex;gap:6px;">
          <button class="pill-btn pill-btn-soft" id="cust-share-json" style="min-height:34px;padding:0 12px;font-size:12px;">Paylaş</button>
          <button class="pill-btn pill-btn-soft" id="cust-reset-all" style="min-height:34px;padding:0 12px;font-size:12px;">Sıfırla</button>
          <button class="pill-btn pill-btn-primary" id="cust-done-btn" style="min-height:34px;padding:0 14px;font-size:12px;">Bitti</button>
        </div>
      </div>
      <div class="segment-row">
        <button class="segment-btn ${this.activeTab === 'colors' ? 'is-active' : ''}" data-cust-tab="colors">Renkler</button>
        <button class="segment-btn ${this.activeTab === 'boxes' ? 'is-active' : ''}" data-cust-tab="boxes">Kutular</button>
        <button class="segment-btn ${this.activeTab === 'positions' ? 'is-active' : ''}" data-cust-tab="positions">Konum</button>
        <button class="segment-btn ${this.activeTab === 'blur' ? 'is-active' : ''}" data-cust-tab="blur">Blur</button>
      </div>
      ${tabHtml}
    `;

    this.drawerRoot.querySelector('#cust-done-btn')?.addEventListener('click', () => this.close());
    this.drawerRoot.querySelector('#cust-reset-all')?.addEventListener('click', () => {
      const def = createDefaultCustomization();
      saveCustomization(def);
      applyCustomizationToDom(def);
      this.onChange(def);
      this.render();
      this.showToast('Varsayılan görünüme dönüldü.');
    });
    this.drawerRoot.querySelector('#cust-share-json')?.addEventListener('click', async () => {
      const text = JSON.stringify(this.getConfig(), null, 2);
      try {
        await navigator.clipboard.writeText(text);
        this.showToast('Özelleştirme JSON panoya kopyalandı.');
      } catch (_) {
        this.showToast('Kopyalanamadı.');
      }
    });
    this.drawerRoot.querySelectorAll('[data-cust-tab]').forEach((btn) => {
      btn.addEventListener('click', () => {
        this.activeTab = btn.getAttribute('data-cust-tab');
        this.render();
      });
    });
    this.drawerRoot.querySelectorAll('[data-pick-box]').forEach((btn) => {
      btn.addEventListener('click', () => {
        this.selectedBox = btn.getAttribute('data-pick-box');
        this.render();
      });
    });
    this.drawerRoot.querySelectorAll('[data-global-color]').forEach((inp) => {
      inp.addEventListener('input', (e) => {
        const prop = inp.getAttribute('data-global-color');
        this.update((c) => { c[modeKey][prop] = e.target.value; });
      });
    });
    this.drawerRoot.querySelector('#box-bg-color-input')?.addEventListener('input', (e) => {
      this.update((c) => { c[modeKey].boxes[this.selectedBox].bgColor = e.target.value; });
    });
    this.drawerRoot.querySelectorAll('[data-box-slider]').forEach((sl) => {
      sl.addEventListener('input', (e) => {
        const prop = sl.getAttribute('data-box-slider');
        const val = Number(e.target.value);
        this.update((c) => { c[modeKey].boxes[this.selectedBox][prop] = val; });
        const labelVal = sl.previousElementSibling?.querySelector('span:last-child');
        if (labelVal) {
          labelVal.textContent = prop === 'cornerRadiusDp' ? `${val}dp` : (prop === 'offsetY' ? `${val}px` : `%${val}`);
        }
      });
    });
    this.drawerRoot.querySelector('#spacing-slider')?.addEventListener('input', (e) => {
      const val = Number(e.target.value);
      this.update((c) => {
        Object.values(c[modeKey].boxes).forEach((b) => { b.spacingDp = val; });
      });
      const labelVal = e.target.previousElementSibling?.querySelector('span:last-child');
      if (labelVal) labelVal.textContent = `${val}dp`;
    });
    this.drawerRoot.querySelector('#blur-len-slider')?.addEventListener('input', (e) => {
      const val = Number(e.target.value);
      this.update((c) => { c.blurLength = val; });
      const labelVal = e.target.previousElementSibling?.querySelector('span:last-child');
      if (labelVal) labelVal.textContent = String(val);
    });
    this.drawerRoot.querySelector('#blur-str-slider')?.addEventListener('input', (e) => {
      const val = Number(e.target.value);
      this.update((c) => { c.blurStrength = val; });
      const labelVal = e.target.previousElementSibling?.querySelector('span:last-child');
      if (labelVal) labelVal.textContent = String(val);
    });
  }
}
