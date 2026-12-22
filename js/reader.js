/**
 * Okudum Web — Full-screen Cevşen-ül Kebir Reader (1-to-1 port of Android ReadingGuideSheet.kt
 * & CevsenCustomizerSheets.kt) + Kur'an Mushaf Guide.
 * - VerticalPager (scroll-snap) with one Bâb per full-screen page
 * - Single crisp digital computer Arabic font
 * - Smart 3 / 2 / 1 column single-line-verified invocation grid with minimal dot separators
 * - Clean refrain with Arabic-Indic Bâb medallion ﴿٢١﴾
 * - Floating bottom "Okudum Olarak İşaretle" pill (no solid bottom bar)
 */
import { loadCevsenSettings, saveCevsenSettings } from './storage.js';

export const CEVSEN_BACKGROUNDS = [
  { id: 'PAPER_PARCHMENT', label: 'Krem Sayfa', texture: './assets/textures/paper_parchment.jpg', baseColor: '#F6EAD7', isTexture: true },
  { id: 'PAPER_OTTOMAN', label: 'Osmanlı Parşömen', texture: './assets/textures/paper_ottoman.jpg', baseColor: '#EBD9B7', isTexture: true },
  { id: 'PAPER_LINEN', label: 'Keten Kağıt', texture: './assets/textures/paper_linen.jpg', baseColor: '#F7F5F0', isTexture: true },
  { id: 'PAPER_NIGHT', label: 'Gece Dokusu', texture: './assets/textures/paper_night.jpg', baseColor: '#1D1B18', isTexture: true },
  { id: 'SOLID_CREAM', label: 'Düz Krem', texture: null, baseColor: '#F6EAD7', isTexture: false },
  { id: 'SOLID_WHITE', label: 'Saf Beyaz', texture: null, baseColor: '#FFFFFF', isTexture: false },
  { id: 'SOLID_SEPIA', label: 'Sepya', texture: null, baseColor: '#EFE2C8', isTexture: false },
  { id: 'SOLID_DARK', label: 'Gece Siyahı', texture: null, baseColor: '#161513', isTexture: false },
  { id: 'SOLID_PURE_BLACK', label: 'Tam Siyah', texture: null, baseColor: '#000000', isTexture: false },
  { id: 'SOLID_NAVY', label: 'Lacivert', texture: null, baseColor: '#0F172A', isTexture: false },
  { id: 'CUSTOM_COLOR', label: 'Özel Renk', texture: null, baseColor: '#FFFFFF', isTexture: false }
];

const ARABIC_BASMALA = 'بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيمِ';
const TR_BASMALA = 'Bismillâhirrahmânirrahîm';
const COMPUTER_ARABIC_FONT = "'Noto Naskh Arabic', system-ui, -apple-system, sans-serif";

let cevsenCache = null;
let measureCtx = null;

function getMeasureCtx() {
  if (!measureCtx) {
    const c = document.createElement('canvas');
    measureCtx = c.getContext('2d');
  }
  return measureCtx;
}

async function loadCevsenDataset() {
  if (cevsenCache) return cevsenCache;
  const resp = await fetch('./assets/data/cevsen_babs.json');
  const data = await resp.json();
  const byNum = new Map();
  (data.babs || []).forEach((b, i) => {
    byNum.set(b.babNumber || i + 1, b);
  });
  cevsenCache = { byNum, closingDua: data.closingDua || null };
  return cevsenCache;
}

function toArabicIndic(num) {
  const digits = ['٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'];
  return String(num).replace(/\d/g, (d) => digits[Number(d)]);
}

function hexLuminance(hex) {
  const clean = String(hex || '#FFFFFF').replace('#', '');
  const full = clean.length === 3 ? clean.split('').map((c) => c + c).join('') : clean.padEnd(6, '0');
  const r = parseInt(full.slice(0, 2), 16) / 255;
  const g = parseInt(full.slice(2, 4), 16) / 255;
  const b = parseInt(full.slice(4, 6), 16) / 255;
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function escapeHtml(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function splitArabicOpeningPrefix(rawPhrases) {
  const clean = (rawPhrases || []).map((s) => String(s || '').trim()).filter(Boolean);
  if (!clean.length) return { introLine: null, invocations: [] };
  if (clean.length === 11) {
    return { introLine: clean[0], invocations: clean.slice(1) };
  }
  const first = clean[0];
  const yaIdx = first.indexOf(' يَا ');
  if (yaIdx > 0 && !first.startsWith('يَا')) {
    return {
      introLine: first.slice(0, yaIdx).trim(),
      invocations: [first.slice(yaIdx + 1).trim(), ...clean.slice(1)]
    };
  }
  return { introLine: null, invocations: clean };
}

function splitLatinOpeningPrefix(rawPhrases) {
  const clean = (rawPhrases || []).map((s) => String(s || '').trim()).filter(Boolean);
  if (!clean.length) return { introLine: null, invocations: [] };
  if (clean.length === 11) {
    return { introLine: clean[0], invocations: clean.slice(1) };
  }
  return { introLine: null, invocations: clean };
}

function chunkArray(arr, size) {
  const out = [];
  for (let i = 0; i < arr.length; i += size) {
    out.push(arr.slice(i, i + size));
  }
  return out;
}

/**
 * Single-line verification matching Android ReadingGuideSheet.kt CevsenStructuredPhraseGrid:
 * If 3-per-row would wrap any phrase onto 2 lines -> drop to 2-per-row.
 * If 2-per-row would wrap any phrase onto 2 lines -> drop to 1-per-row.
 */
function resolvePhraseColumns(phrases, fontCss, availableWidthPx, dotSlotPx) {
  const ctx = getMeasureCtx();
  if (!ctx || !phrases.length) return 1;
  ctx.font = fontCss;
  const safetyPx = 8;

  const fitsSingleLine = (text, maxW) => {
    if (maxW <= 0) return false;
    return ctx.measureText(text).width <= maxW;
  };

  const cell3 = Math.floor((availableWidthPx - dotSlotPx * 2) / 3) - safetyPx;
  const cell2 = Math.floor((availableWidthPx - dotSlotPx) / 2) - safetyPx;

  const canUse3 = phrases.length >= 3 && chunkArray(phrases, 3).every((row) => {
    if (row.length === 3) return row.every((p) => fitsSingleLine(p, cell3));
    if (row.length === 2) return row.every((p) => fitsSingleLine(p, cell2));
    return true;
  });
  if (canUse3) return 3;

  const canUse2 = phrases.length >= 2 && chunkArray(phrases, 2).every((row) => {
    if (row.length === 2) return row.every((p) => fitsSingleLine(p, cell2));
    return true;
  });
  return canUse2 ? 2 : 1;
}

function renderStructuredGridHtml({ introLine, phrases, fontSizePx, lineHeightRatio, fontFamily, fontWeight, color, isRtl, availableWidthPx, fontScale }) {
  if (!phrases.length && !introLine) return '';
  const dotSizePx = Math.round(10 * Math.min(1.25, Math.max(0.85, fontScale)));
  const fontCss = `${fontWeight} ${fontSizePx}px ${fontFamily}`;
  const cols = resolvePhraseColumns(phrases, fontCss, availableWidthPx, dotSizePx);
  const rows = cols === 1 ? phrases.map((p) => [p]) : chunkArray(phrases, cols);
  const rowGap = cols === 3
    ? Math.round(11 * Math.min(1.35, Math.max(0.85, fontScale)))
    : cols === 2
      ? Math.round(10 * Math.min(1.35, Math.max(0.85, fontScale)))
      : Math.round(9 * Math.min(1.35, Math.max(0.85, fontScale)));

  const dirAttr = isRtl ? 'dir="rtl"' : 'dir="ltr"';
  const styleBase = `font-family:${fontFamily};font-weight:${fontWeight};font-size:${fontSizePx.toFixed(1)}px;line-height:${lineHeightRatio};color:${color};`;

  let html = `<div class="cevsen-rows" ${dirAttr} style="gap:${rowGap}px;">`;
  if (introLine) {
    html += `<div class="cevsen-intro-line" style="${styleBase}">${escapeHtml(introLine)}</div>`;
  }
  for (const rowItems of rows) {
    if (rowItems.length === 1) {
      html += `<div class="cevsen-row"><div class="cevsen-cell" style="${styleBase}">${escapeHtml(rowItems[0])}</div></div>`;
    } else {
      const cells = rowItems
        .map((item) => `<div class="cevsen-cell" style="${styleBase}">${escapeHtml(item)}</div>`)
        .join(`<span class="cevsen-dot-sep" style="width:${dotSizePx}px;height:${dotSizePx}px;color:${color};" aria-hidden="true"></span>`);
      html += `<div class="cevsen-row">${cells}</div>`;
    }
  }
  html += `</div>`;
  return html;
}

export class ReadingGuideController {
  constructor(readerRoot, sheetRoot, showToast) {
    this.readerRoot = readerRoot;
    this.sheetRoot = sheetRoot;
    this.showToast = showToast;
    this.guide = null;
    this.isCompleted = false;
    this.onMarkCompleted = null;
    this.settings = loadCevsenSettings(false);
    this.dataset = null;
    this.currentPageIndex = 0;
    this.pages = [];
  }

  async open({ guide, isCompleted, isDarkApp, onMarkCompleted }) {
    this.guide = guide;
    this.isCompleted = Boolean(isCompleted);
    this.onMarkCompleted = onMarkCompleted;
    this.settings = loadCevsenSettings(isDarkApp);
    this.currentPageIndex = 0;

    this.readerRoot.classList.remove('hidden');
    document.body.style.overflow = 'hidden';

    if (guide.kind === 'CEVSEN' && !this.dataset) {
      this.readerRoot.innerHTML = `<div style="margin:auto;text-align:center;font-weight:700;">Cevşen yükleniyor...</div>`;
      try {
        this.dataset = await loadCevsenDataset();
      } catch (err) {
        this.showToast('Cevşen metni yüklenemedi.');
      }
    }
    this.render();
  }

  close() {
    this.readerRoot.classList.add('hidden');
    this.readerRoot.innerHTML = '';
    document.body.style.overflow = '';
    this.guide = null;
  }

  updateSettings(patch) {
    this.settings = { ...this.settings, ...patch };
    saveCevsenSettings(this.settings);
    const prevIdx = this.currentPageIndex;
    this.render();
    const pager = this.readerRoot.querySelector('.cevsen-pager');
    if (pager && prevIdx > 0) {
      const target = pager.querySelector(`[data-page-idx="${prevIdx}"]`);
      if (target) target.scrollIntoView({ behavior: 'instant' });
    }
  }

  buildSubtitleForPage(pageIndex) {
    if (this.guide.kind !== 'CEVSEN') return this.guide.detailSubtitle;
    const page = this.pages[pageIndex];
    const label = !page
      ? this.guide.detailSubtitle
      : page.type === 'closingDua'
        ? 'Cevşen Kapanış Duası'
        : `${page.babNumber}. Bâb`;
    return this.pages.length > 1 ? `${label} · ${pageIndex + 1}/${this.pages.length}` : label;
  }

  render() {
    if (!this.guide) return;
    const isCevsen = this.guide.kind === 'CEVSEN';
    const isDarkApp = document.body.classList.contains('theme-dark');
    const defaultBgId = isDarkApp ? 'SOLID_PURE_BLACK' : 'SOLID_WHITE';
    const bgObj = CEVSEN_BACKGROUNDS.find((b) => b.id === this.settings.backgroundStyle)
      || CEVSEN_BACKGROUNDS.find((b) => b.id === defaultBgId)
      || CEVSEN_BACKGROUNDS[5];
    const effectiveBg = bgObj.id === 'CUSTOM_COLOR' ? this.settings.customBgColor : bgObj.baseColor;
    const isDarkPage = isCevsen ? hexLuminance(effectiveBg) < 0.42 : isDarkApp;

    const primaryInk = isDarkPage ? '#F3EFEA' : '#161412';
    const mutedInk = isDarkPage ? 'rgba(243,239,234,0.62)' : 'rgba(22,20,18,0.62)';
    const refrainColor = isDarkPage ? '#E88686' : '#A82C2C';
    const dividerColor = isDarkPage ? 'rgba(243,239,234,0.09)' : 'rgba(22,20,18,0.09)';
    const btnBg = isDarkPage ? 'rgba(243,239,234,0.11)' : 'rgba(22,20,18,0.065)';
    const topScrim = isCevsen
      ? `${effectiveBg}${bgObj.texture ? 'CC' : 'E8'}`
      : 'transparent';

    this.readerRoot.style.backgroundColor = isCevsen ? effectiveBg : 'var(--canvas-bg)';
    this.readerRoot.style.backgroundImage = isCevsen && bgObj.texture ? `url('${bgObj.texture}')` : 'none';
    this.readerRoot.style.color = isCevsen ? primaryInk : 'var(--primary-text)';

    const scale = this.settings.fontScale || 1.20;
    const babList = this.guide.babNumbers || [];
    const hasExtraModes = this.settings.showTranslit || this.settings.showMeaning;
    const availableWidthPx = Math.min(window.innerWidth - 36, 624);

    this.pages = [];
    if (isCevsen) {
      babList.forEach((babNum, idx) => {
        this.pages.push({ type: 'bab', babNumber: babNum, isFirstBab: idx === 0 });
      });
      if (this.guide.includesClosingDua && this.dataset?.closingDua) {
        this.pages.push({ type: 'closingDua' });
      }
    }

    let mainContentHtml = '';
    if (isCevsen) {
      const arabicSizePx = 22.5 * scale;
      const refrainSizePx = 20 * scale;
      const basmalaSizePx = 23 * scale;

      const pagesHtml = this.pages.map((page, pageIdx) => {
        let inner = '';
        if (page.type === 'bab') {
          if (page.isFirstBab) {
            inner += `<div style="width:100%;text-align:center;padding:4px 0 6px;">`;
            if (this.settings.showArabic) {
              inner += `<div dir="rtl" style="font-family:${COMPUTER_ARABIC_FONT};font-size:${basmalaSizePx.toFixed(1)}px;line-height:1.85;color:${primaryInk};">${ARABIC_BASMALA}</div>`;
            }
            if (this.settings.showTranslit || !this.settings.showArabic) {
              inner += `<div style="margin-top:4px;font-weight:600;font-size:${(14.5 * scale).toFixed(1)}px;color:${this.settings.showArabic ? mutedInk : primaryInk};">${TR_BASMALA}</div>`;
            }
            inner += `</div>`;
          }

          inner += `<div class="cevsen-bab-label">${page.babNumber}. Bâb</div>`;
          const bab = this.dataset?.byNum?.get(page.babNumber);

          if (bab) {
            if (this.settings.showArabic && bab.arabic?.length) {
              const parsed = splitArabicOpeningPrefix(bab.arabic);
              inner += renderStructuredGridHtml({
                introLine: parsed.introLine,
                phrases: parsed.invocations,
                fontSizePx: arabicSizePx,
                lineHeightRatio: 1.72,
                fontFamily: COMPUTER_ARABIC_FONT,
                fontWeight: 400,
                color: primaryInk,
                isRtl: true,
                availableWidthPx,
                fontScale: scale
              });
              if (bab.refrain?.arabic) {
                inner += `<div class="cevsen-refrain-clean" style="font-family:${COMPUTER_ARABIC_FONT};font-size:${refrainSizePx.toFixed(1)}px;color:${refrainColor};">${escapeHtml(bab.refrain.arabic.trim())}&nbsp;&nbsp;﴿${toArabicIndic(page.babNumber)}﴾</div>`;
              }
            }

            if (this.settings.showTranslit && bab.transliteration?.length) {
              if (this.settings.showArabic) {
                inner += `<div style="width:100%;height:1px;background:${dividerColor};"></div>`;
              }
              const parsedTr = splitLatinOpeningPrefix(bab.transliteration);
              inner += renderStructuredGridHtml({
                introLine: parsedTr.introLine,
                phrases: parsedTr.invocations,
                fontSizePx: 14.5 * scale,
                lineHeightRatio: 1.52,
                fontFamily: "'Plus Jakarta Sans', system-ui, sans-serif",
                fontWeight: 500,
                color: this.settings.showArabic ? mutedInk : primaryInk,
                isRtl: false,
                availableWidthPx,
                fontScale: scale
              });
              if (bab.refrain?.transliteration) {
                inner += `<div style="width:100%;text-align:center;font-weight:600;font-size:${(13.5 * scale).toFixed(1)}px;line-height:1.48;color:${refrainColor};opacity:0.9;">${escapeHtml(bab.refrain.transliteration.trim())}</div>`;
              }
            }

            if (this.settings.showMeaning && bab.meaning?.length) {
              if (this.settings.showArabic || this.settings.showTranslit) {
                inner += `<div style="width:100%;height:1px;background:${dividerColor};"></div>`;
              }
              const parsedM = splitLatinOpeningPrefix(bab.meaning);
              inner += renderStructuredGridHtml({
                introLine: parsedM.introLine,
                phrases: parsedM.invocations,
                fontSizePx: 13.5 * scale,
                lineHeightRatio: 1.52,
                fontFamily: "'Plus Jakarta Sans', system-ui, sans-serif",
                fontWeight: 400,
                color: mutedInk,
                isRtl: false,
                availableWidthPx,
                fontScale: scale
              });
              if (bab.refrain?.meaning) {
                inner += `<div style="width:100%;text-align:center;font-weight:500;font-size:${(12.5 * scale).toFixed(1)}px;line-height:1.45;color:${refrainColor};opacity:0.84;">${escapeHtml(bab.refrain.meaning.trim())}</div>`;
              }
            }
          }
        } else {
          // Closing Dua page
          const dua = this.dataset.closingDua;
          const dotInline = `<span class="cevsen-dot-sep" style="color:${primaryInk};vertical-align:middle;margin:0 4px;"></span>`;
          inner += `
            <div style="text-align:center;">
              <div style="font-size:11px;font-weight:600;letter-spacing:0.8px;color:${refrainColor};">100. BÂB SONU DUASI</div>
              <h3 style="margin:4px 0 0;font-size:19px;font-weight:700;color:${primaryInk};">Cevşen Kapanış Duası</h3>
            </div>
          `;
          if (this.settings.showArabic && dua.arabic?.length) {
            const para = dua.arabic.map((s) => escapeHtml(s.trim())).filter(Boolean).join(dotInline);
            inner += `<div dir="rtl" style="width:100%;text-align:center;font-family:${COMPUTER_ARABIC_FONT};font-size:${(21.5 * scale).toFixed(1)}px;line-height:1.92;color:${primaryInk};">${para}</div>`;
          }
          if (this.settings.showTranslit && dua.transliteration?.length) {
            if (this.settings.showArabic) inner += `<div style="width:100%;height:1px;background:${dividerColor};"></div>`;
            const para = dua.transliteration.map((s) => escapeHtml(s.trim())).filter(Boolean).join(dotInline);
            inner += `<div style="width:100%;text-align:center;font-weight:500;font-size:${(14.5 * scale).toFixed(1)}px;line-height:1.65;color:${this.settings.showArabic ? mutedInk : primaryInk};">${para}</div>`;
          }
          if (this.settings.showMeaning && dua.meaning?.length) {
            if (this.settings.showArabic || this.settings.showTranslit) inner += `<div style="width:100%;height:1px;background:${dividerColor};"></div>`;
            const para = dua.meaning.map((s) => escapeHtml(s.trim())).filter(Boolean).join(dotInline);
            inner += `<div style="width:100%;text-align:center;font-size:${(13.5 * scale).toFixed(1)}px;line-height:1.62;color:${mutedInk};">${para}</div>`;
          }
        }
        return `<section class="cevsen-page-card" data-page-idx="${pageIdx}"><div class="cevsen-page-inner">${inner}</div></section>`;
      }).join('');

      mainContentHtml = `<main class="cevsen-pager" id="cevsen-pager">${pagesHtml}</main>`;
    } else {
      // Kur'an Mushaf Guide
      let qHtml = `
        <div class="empty-state" style="margin:8px 0;padding:18px 20px;border-radius:30px;">
          <div style="font-size:12px;font-weight:700;letter-spacing:0.8px;color:var(--on-card-muted);">${escapeHtml(this.guide.title)}</div>
          <h2 style="font-size:28px;font-family:var(--font-display);margin:4px 0 3px;">${escapeHtml(this.guide.assignmentHeadline)}</h2>
          <p style="font-weight:700;font-size:13px;">${escapeHtml(this.guide.detailSubtitle)}</p>
        </div>
      `;
      if (this.guide.mushafPageRange) {
        qHtml += `<div class="quran-row"><span style="color:var(--on-card-muted);">Mushaf Sayfaları</span><span style="font-family:var(--font-display);font-size:16px;">${escapeHtml(this.guide.mushafPageRange)}</span></div>`;
      }
      if (this.guide.surahSummary) {
        qHtml += `<div class="quran-row"><span style="color:var(--on-card-muted);">Sure Aralığı</span><span>${escapeHtml(this.guide.surahSummary)}</span></div>`;
      }
      if (this.guide.hizbBreakdown?.length) {
        qHtml += `<div class="section-kicker">HİZB DAĞILIMI (HER CÜZ 4 HİZB)</div>`;
        for (const line of this.guide.hizbBreakdown) {
          qHtml += `<div class="quran-row"><span>${escapeHtml(line)}</span></div>`;
        }
      }
      mainContentHtml = `<main class="reader-scroll"><div class="reader-column">${qHtml}</div></main>`;
    }

    const monoBtnBg = isDarkPage ? '#FFFFFF' : '#15120F';
    const monoBtnInk = isDarkPage ? '#15120F' : '#FFFFFF';

    this.readerRoot.innerHTML = `
      <header class="reader-topbar" style="background:${topScrim};">
        <button class="reader-circle-btn" id="reader-back-btn" style="background:${btnBg};color:${primaryInk};" aria-label="Geri">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" width="21" height="21"><path d="M19 12H5"/><path d="M12 19l-7-7 7-7"/></svg>
        </button>
        <div class="reader-title-wrap">
          <h2 class="reader-title">${escapeHtml(this.guide.assignmentHeadline)}</h2>
          <div class="reader-subtitle" id="reader-subtitle">${escapeHtml(this.buildSubtitleForPage(this.currentPageIndex))}</div>
        </div>
        ${isCevsen ? `
          <button class="reader-circle-btn" id="reader-ba-btn" style="background:${btnBg};color:${primaryInk};" aria-label="Arapça, Okunuş ve Meal ayarları" title="Okuma İçeriği">
            <span class="ba-glyph">ب</span>
            ${hasExtraModes ? '<span class="ba-active-dot"></span>' : ''}
          </button>
          <button class="reader-circle-btn" id="reader-tune-btn" style="background:${btnBg};color:${primaryInk};" aria-label="Okuma özelleştirme" title="Okuma Özelleştirme">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round" width="19" height="19"><line x1="4" y1="21" x2="4" y2="14"/><line x1="4" y1="10" x2="4" y2="3"/><line x1="12" y1="21" x2="12" y2="12"/><line x1="12" y1="8" x2="12" y2="3"/><line x1="20" y1="21" x2="20" y2="16"/><line x1="20" y1="12" x2="20" y2="3"/><line x1="1" y1="14" x2="7" y2="14"/><line x1="9" y1="8" x2="15" y2="8"/><line x1="17" y1="16" x2="23" y2="16"/></svg>
          </button>
        ` : ''}
      </header>
      ${mainContentHtml}
      ${!this.isCompleted ? `
        <div class="reader-floating-cta-wrap">
          <button class="reader-floating-cta" id="reader-mark-done-btn" style="background:${monoBtnBg};color:${monoBtnInk};">
            Okudum Olarak İşaretle
          </button>
        </div>
      ` : ''}
    `;

    this.readerRoot.querySelector('#reader-back-btn')?.addEventListener('click', () => this.close());
    this.readerRoot.querySelector('#reader-ba-btn')?.addEventListener('click', () => this.openTextModesSheet());
    this.readerRoot.querySelector('#reader-tune-btn')?.addEventListener('click', () => this.openCustomizerSheet());
    this.readerRoot.querySelector('#reader-mark-done-btn')?.addEventListener('click', () => {
      if (this.onMarkCompleted) this.onMarkCompleted();
      this.close();
    });

    // Track current snapped Bâb page on scroll to update topbar subtitle dynamically
    const pager = this.readerRoot.querySelector('#cevsen-pager');
    const subEl = this.readerRoot.querySelector('#reader-subtitle');
    if (pager && subEl && this.pages.length > 1) {
      let rafId = null;
      pager.addEventListener('scroll', () => {
        if (rafId) return;
        rafId = requestAnimationFrame(() => {
          rafId = null;
          const cards = pager.querySelectorAll('.cevsen-page-card');
          const mid = pager.scrollTop + pager.clientHeight * 0.4;
          let activeIdx = 0;
          cards.forEach((el, idx) => {
            if (el.offsetTop <= mid) activeIdx = idx;
          });
          if (activeIdx !== this.currentPageIndex) {
            this.currentPageIndex = activeIdx;
            subEl.textContent = this.buildSubtitleForPage(activeIdx);
          }
        });
      }, { passive: true });
    }
  }

  openTextModesSheet() {
    const renderSheet = () => {
      const s = this.settings;
      this.sheetRoot.classList.remove('hidden');
      this.sheetRoot.innerHTML = `
        <div class="sheet-panel">
          <div class="sheet-handle"></div>
          <h2 style="margin:2px 0 2px;font-size:21px;font-weight:800;">Okuma İçeriği</h2>
          <p class="sheet-sub" style="margin-bottom:14px;">Arapça metin, okunuş ve meal görünürlüğü</p>
          ${this.renderModeRow('showArabic', 'Arapça', 'Orijinal harekeli Arapça metin', s.showArabic)}
          ${this.renderModeRow('showTranslit', 'Okunuş', 'Türkçe harflerle okunuş (transkript)', s.showTranslit)}
          ${this.renderModeRow('showMeaning', 'Meal', 'Duaların Türkçe anlamı (meal)', s.showMeaning)}
        </div>
      `;
      this.sheetRoot.onclick = (e) => { if (e.target === this.sheetRoot) this.closeSheet(); };
      this.sheetRoot.querySelectorAll('[data-mode-key]').forEach((row) => {
        row.addEventListener('click', () => {
          const key = row.getAttribute('data-mode-key');
          const next = { ...this.settings, [key]: !this.settings[key] };
          if (!next.showArabic && !next.showTranslit && !next.showMeaning) {
            this.showToast('En az bir metin türü açık kalmalıdır.');
            return;
          }
          this.updateSettings(next);
          renderSheet();
        });
      });
    };
    renderSheet();
  }

  renderModeRow(key, title, desc, on) {
    return `
      <div class="toggle-row" data-mode-key="${key}" role="switch" aria-checked="${on}" style="border:none;border-radius:22px;">
        <div>
          <div class="choice-title">${title}</div>
          <div class="choice-desc">${desc}</div>
        </div>
        <div class="switch-track ${on ? 'is-on' : ''}"><div class="switch-thumb"></div></div>
      </div>
    `;
  }

  openCustomizerSheet() {
    const renderSheet = () => {
      const s = this.settings;
      const textures = CEVSEN_BACKGROUNDS.filter((b) => b.isTexture);
      const solids = CEVSEN_BACKGROUNDS.filter((b) => !b.isTexture);

      this.sheetRoot.classList.remove('hidden');
      this.sheetRoot.innerHTML = `
        <div class="sheet-panel">
          <div class="sheet-handle"></div>
          <div class="sheet-header" style="margin-bottom:14px;">
            <h2 style="font-size:21px;font-weight:800;">Okuma Özelleştirme</h2>
            <button class="pill-btn pill-btn-soft" id="cevsen-reset-btn" style="width:auto;min-height:36px;padding:0 12px;font-size:12px;">Varsayılana Dön</button>
          </div>

          <div class="slider-row" style="background:var(--card-bg);padding:12px 14px;border-radius:22px;">
            <div class="slider-head">
              <span>Yazı Boyutu</span>
              <span id="font-scale-pct">%${Math.round((s.fontScale || 1.2) * 100)}</span>
            </div>
            <input type="range" id="cevsen-font-slider" min="0.78" max="1.65" step="0.02" value="${s.fontScale || 1.2}" />
          </div>

          <div class="field-label" style="margin-top:16px;">Sayfa Dokuları</div>
          <div class="swatch-scroll">
            ${textures.map((t) => `
              <button class="texture-item ${s.backgroundStyle === t.id ? 'is-selected' : ''}" data-bg="${t.id}">
                <div class="texture-thumb" style="background-image:url('${t.texture}');background-color:${t.baseColor};">
                  ${s.backgroundStyle === t.id ? '<span style="width:24px;height:24px;border-radius:50%;background:#111;color:#fff;display:flex;align-items:center;justify-content:center;font-size:13px;">✓</span>' : ''}
                </div>
                <span style="font-size:11px;font-weight:700;">${t.label}</span>
              </button>
            `).join('')}
          </div>

          <div class="field-label" style="margin-top:14px;">Düz Arkaplanlar</div>
          <div class="swatch-scroll">
            ${solids.map((b) => {
              const col = b.id === 'CUSTOM_COLOR' ? s.customBgColor : b.baseColor;
              const dark = hexLuminance(col) < 0.44;
              return `
                <button class="color-swatch-item ${s.backgroundStyle === b.id ? 'is-selected' : ''}" data-bg="${b.id}">
                  <div class="color-swatch-circle" style="background:${col};color:${dark ? '#fff' : '#111'};">
                    ${s.backgroundStyle === b.id ? '✓' : (b.id === 'CUSTOM_COLOR' ? '🎨' : '')}
                  </div>
                  <span style="font-size:11px;font-weight:700;">${b.label}</span>
                </button>
              `;
            }).join('')}
          </div>

          ${s.backgroundStyle === 'CUSTOM_COLOR' ? `
            <div class="toggle-row" style="cursor:default;border:none;border-radius:22px;margin-top:12px;">
              <span class="choice-title">Özel Sayfa Rengi</span>
              <input type="color" id="cevsen-custom-color" value="${s.customBgColor || '#FFFFFF'}" />
            </div>
          ` : ''}
        </div>
      `;

      this.sheetRoot.onclick = (e) => { if (e.target === this.sheetRoot) this.closeSheet(); };
      this.sheetRoot.querySelector('#cevsen-reset-btn')?.addEventListener('click', () => {
        const isDarkApp = document.body.classList.contains('theme-dark');
        this.updateSettings({
          backgroundStyle: isDarkApp ? 'SOLID_PURE_BLACK' : 'SOLID_WHITE',
          customBgColor: isDarkApp ? '#000000' : '#FFFFFF',
          fontScale: 1.20
        });
        renderSheet();
      });
      this.sheetRoot.querySelectorAll('[data-bg]').forEach((btn) => {
        btn.addEventListener('click', () => {
          this.updateSettings({ backgroundStyle: btn.getAttribute('data-bg') });
          renderSheet();
        });
      });
      this.sheetRoot.querySelector('#cevsen-font-slider')?.addEventListener('input', (e) => {
        const val = parseFloat(e.target.value);
        const pctEl = this.sheetRoot.querySelector('#font-scale-pct');
        if (pctEl) pctEl.textContent = `%${Math.round(val * 100)}`;
        this.updateSettings({ fontScale: val });
      });
      this.sheetRoot.querySelector('#cevsen-custom-color')?.addEventListener('input', (e) => {
        this.updateSettings({ customBgColor: e.target.value, backgroundStyle: 'CUSTOM_COLOR' });
      });
    };
    renderSheet();
  }

  closeSheet() {
    this.sheetRoot.classList.add('hidden');
    this.sheetRoot.innerHTML = '';
  }
}
