/**
 * Okudum Web — Pure domain logic ported 1:1 from Android ReadingModels.kt & ReadingPresets.kt
 */

export const MONTHS_TR = [
  'Ocak', 'Şubat', 'Mart', 'Nisan', 'Mayıs', 'Haziran',
  'Temmuz', 'Ağustos', 'Eylül', 'Ekim', 'Kasım', 'Aralık'
];

export const WEEKDAYS_SHORT_TR = ['Pt', 'Sa', 'Ça', 'Pe', 'Cu', 'Ct', 'Pz'];

export function toIsoDate(date) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function todayIso() {
  return toIsoDate(new Date());
}

export function parseIsoDate(iso) {
  if (!iso || typeof iso !== 'string') return new Date();
  const [y, m, d] = iso.split('-').map(Number);
  if (!y || !m || !d) return new Date();
  return new Date(y, m - 1, d);
}

export function addDaysIso(iso, delta) {
  const dt = parseIsoDate(iso);
  dt.setDate(dt.getDate() + delta);
  return toIsoDate(dt);
}

export function daysBetweenIso(startIso, endIso) {
  const a = parseIsoDate(startIso);
  const b = parseIsoDate(endIso);
  const utcA = Date.UTC(a.getFullYear(), a.getMonth(), a.getDate());
  const utcB = Date.UTC(b.getFullYear(), b.getMonth(), b.getDate());
  return Math.round((utcB - utcA) / 86400000);
}

export function formatFriendlyDate(iso) {
  const today = todayIso();
  if (iso === today) return 'Bugün';
  if (iso === addDaysIso(today, -1)) return 'Dün';
  const d = parseIsoDate(iso);
  return `${d.getDate()} ${MONTHS_TR[d.getMonth()]}`;
}

export function getWeekDates(anchorIso) {
  const d = parseIsoDate(anchorIso);
  const mondayOffset = (d.getDay() + 6) % 7;
  const monday = new Date(d.getFullYear(), d.getMonth(), d.getDate() - mondayOffset);
  return Array.from({ length: 7 }, (_, i) => {
    const dt = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + i);
    return toIsoDate(dt);
  });
}

export function getMonthGridDates(year, monthIndex) {
  const first = new Date(year, monthIndex, 1);
  const mondayOffset = (first.getDay() + 6) % 7;
  const start = new Date(year, monthIndex, 1 - mondayOffset);
  const daysInMonth = new Date(year, monthIndex + 1, 0).getDate();
  const totalCells = Math.ceil((mondayOffset + daysInMonth) / 7) * 7;
  return Array.from({ length: totalCells }, (_, i) => {
    const dt = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i);
    return {
      iso: toIsoDate(dt),
      day: dt.getDate(),
      inMonth: dt.getMonth() === monthIndex
    };
  });
}

export const QURAN_JUZ_LIST = [
  [1, 1, 20, 'Fâtiha 1', 'Bakara 141'],
  [2, 21, 40, 'Bakara 142', 'Bakara 252'],
  [3, 41, 60, 'Bakara 253', 'Âl-i İmrân 92'],
  [4, 61, 80, 'Âl-i İmrân 93', 'Nisâ 23'],
  [5, 81, 100, 'Nisâ 24', 'Nisâ 147'],
  [6, 101, 120, 'Nisâ 148', 'Mâide 81'],
  [7, 121, 140, 'Mâide 82', "En'âm 110"],
  [8, 141, 160, "En'âm 111", "A'râf 87"],
  [9, 161, 180, "A'râf 88", 'Enfâl 40'],
  [10, 181, 200, 'Enfâl 41', 'Tevbe 92'],
  [11, 201, 220, 'Tevbe 93', 'Hûd 5'],
  [12, 221, 240, 'Hûd 6', 'Yûsuf 52'],
  [13, 241, 260, 'Yûsuf 53', 'İbrâhîm 52'],
  [14, 261, 280, 'Hicr 1', 'Nahl 128'],
  [15, 281, 300, 'İsrâ 1', 'Kehf 74'],
  [16, 301, 320, 'Kehf 75', 'Tâhâ 135'],
  [17, 321, 340, 'Enbiyâ 1', 'Hac 78'],
  [18, 341, 360, "Mü'minûn 1", 'Furkân 20'],
  [19, 361, 380, 'Furkân 21', 'Neml 55'],
  [20, 381, 400, 'Neml 56', 'Ankebût 45'],
  [21, 401, 420, 'Ankebût 46', 'Ahzâb 30'],
  [22, 421, 440, 'Ahzâb 31', 'Yâsîn 27'],
  [23, 441, 460, 'Yâsîn 28', 'Zümer 31'],
  [24, 461, 480, 'Zümer 32', 'Fussilet 46'],
  [25, 481, 500, 'Fussilet 47', 'Câsiye 37'],
  [26, 501, 520, 'Ahkâf 1', 'Zâriyât 30'],
  [27, 521, 540, 'Zâriyât 31', 'Hadîd 29'],
  [28, 541, 560, 'Mücâdele 1', 'Tahrîm 12'],
  [29, 561, 580, 'Mülk 1', 'Mürselât 50'],
  [30, 581, 604, "Nebe' 1", 'Nâs 6']
].map(([juzNumber, startPage, endPage, startSurah, endSurah]) => ({
  juzNumber, startPage, endPage, startSurah, endSurah
}));

export const GROUP_PRESETS = [
  {
    id: 'preset_group_cevsen',
    kind: 'CEVSEN',
    title: 'Cevşen',
    unitName: 'Bâb',
    subtitle: '100 bâb · 10 kişi',
    itemName: 'Cevşen',
    totalParts: 100,
    participantCount: 10,
    dailyQuota: 10,
    isFlexibleMode: false,
    targetDays: 1
  },
  {
    id: 'preset_group_quran_juz',
    kind: 'QURAN_JUZ',
    title: "Kur'an",
    unitName: 'Cüz',
    subtitle: '30 cüz · 30 kişi',
    itemName: "Kur'an",
    totalParts: 30,
    participantCount: 30,
    dailyQuota: 1,
    isFlexibleMode: false,
    targetDays: 1
  }
];

export function detectPresetKind(itemName, totalParts = null) {
  const norm = String(itemName || '')
    .toLowerCase()
    .replace(/ş/g, 's')
    .replace(/ç/g, 'c')
    .replace(/ü/g, 'u')
    .replace(/ö/g, 'o')
    .replace(/ı/g, 'i')
    .replace(/ğ/g, 'g')
    .replace(/â/g, 'a')
    .replace(/'/g, ' ');
  if (norm.includes('cevsen') || norm.includes('bab')) return 'CEVSEN';
  if (norm.includes('hizb') || norm.includes('hizip') || (norm.includes('kuran') && totalParts === 120)) return 'QURAN_HIZB';
  if (norm.includes('cuz') || norm.includes('kuran') || norm.includes('hatim')) return 'QURAN_JUZ';
  return null;
}

export function formatFixedRange(dayIndex, totalParts, participants, dailyQuota, userPosition) {
  const t = Math.max(1, Number(totalParts) || 1);
  const n = Math.max(1, Number(participants) || 1);
  const q = Math.max(1, Number(dailyQuota) || 1);
  const p = Math.min(n, Math.max(1, Number(userPosition) || 1));

  if (q >= t) return t === 1 ? '1.' : `1-${t}`;

  const groupDailyStep = n * q;
  const dailyAdvance = groupDailyStep >= t ? 0 : groupDailyStep;
  const rawOffset = (p - 1) * q + dayIndex * dailyAdvance;
  const startOffset = ((rawOffset % t) + t) % t;
  const start = startOffset + 1;

  if (startOffset + q <= t) {
    const end = Math.min(startOffset + q, t);
    return start === end ? `${start}.` : `${start}-${end}`;
  }
  const wrappedEnd = startOffset + q - t;
  const seg1 = start === t ? `${t}` : `${start}-${t}`;
  const seg2 = wrappedEnd === 1 ? '1' : `1-${wrappedEnd}`;
  return `${seg1}, ${seg2}`;
}

export function formatFlexibleRange(dayIndex, totalParts, targetDays, memberCount, userPosition) {
  const t = Math.max(1, Number(totalParts) || 1);
  const days = Math.max(1, Number(targetDays) || 1);
  const m = Math.max(1, Number(memberCount) || 1);
  const idx = Math.min(m, Math.max(1, Number(userPosition) || 1)) - 1;
  const cycleDay = ((dayIndex % days) + days) % days;

  const dayBase = Math.floor(t / days);
  const dayRem = t % days;
  const dayPoolCount = dayBase + (cycleDay < dayRem ? 1 : 0);
  const dayStartOffset = cycleDay * dayBase + Math.min(cycleDay, dayRem);

  if (dayPoolCount <= 0) {
    return `${(cycleDay % t) + 1}.`;
  }

  const memberBase = Math.floor(dayPoolCount / m);
  const memberRem = dayPoolCount % m;
  const countForSlot = memberBase + (idx < memberRem ? 1 : 0);

  if (countForSlot <= 0) {
    const start = ((dayStartOffset + (idx % dayPoolCount)) % t) + 1;
    return `${start}.`;
  }

  const memberOffsetInDay = idx * memberBase + Math.min(idx, memberRem);
  const startOffset = (dayStartOffset + memberOffsetInDay) % t;
  const start = startOffset + 1;

  if (startOffset + countForSlot <= t) {
    const end = startOffset + countForSlot;
    return start === end ? `${start}.` : `${start}-${end}`;
  }
  const wrappedEnd = startOffset + countForSlot - t;
  const seg1 = start === t ? `${t}` : `${start}-${t}`;
  const seg2 = wrappedEnd === 1 ? '1' : `1-${wrappedEnd}`;
  return `${seg1}, ${seg2}`;
}

export function groupDisplayTitle(g) {
  return (g.title || '').trim() || (g.itemName || '').trim() || 'Grup';
}

export function groupDisplayUnit(g) {
  if ((g.unitName || '').trim()) return g.unitName.trim();
  const legacy = (g.itemName || '').trim();
  const first = legacy.split(/\s+/)[0] || '';
  const known = ['bab', 'bâb', 'cüz', 'cuz', 'hizb', 'sayfa', 'parça', 'parca', 'bölüm', 'bolum', 'adet'];
  return known.includes(first.toLowerCase()) ? first : legacy;
}

export function isGroupFlexible(g) {
  const members = g.memberUids?.length || 1;
  return Boolean(g.isFlexibleMode) || (members <= 1 && (g.participantCount || 1) <= 1);
}

export function groupEffectiveSlots(g) {
  const members = g.memberUids?.length || 1;
  if (isGroupFlexible(g)) return Math.max(1, members);
  return Math.max(1, Number(g.participantCount) || 1, members);
}

export function groupTargetDays(g) {
  if ((g.targetDays || 0) >= 1) return Math.min(3650, Math.round(g.targetDays));
  const quota = Math.max(1, Number(g.dailyQuota) || 1);
  return Math.max(1, Math.min(3650, Math.ceil((Number(g.totalParts) || 1) / quota)));
}

export function groupPositionForUser(g, userId) {
  const maxSlots = groupEffectiveSlots(g);
  const raw = g.memberPositions?.[userId] || 1;
  return Math.min(maxSlots, Math.max(1, Number(raw) || 1));
}

export function groupEffectiveSlotForBase(g, basePos, dateIso) {
  const n = groupEffectiveSlots(g);
  if (n <= 1) return 1;
  const dayIndex = daysBetweenIso(g.startDateIso || dateIso, dateIso);
  const baseZero = Math.min(n, Math.max(1, basePos)) - 1;
  return ((((baseZero + dayIndex) % n) + n) % n) + 1;
}

export function groupEffectiveSlotForUser(g, dateIso, userId) {
  return groupEffectiveSlotForBase(g, groupPositionForUser(g, userId), dateIso);
}

export function groupBasePosFromEffectiveSlot(g, effSlot, dateIso) {
  const n = groupEffectiveSlots(g);
  if (n <= 1) return 1;
  const dayIndex = daysBetweenIso(g.startDateIso || dateIso, dateIso);
  const effZero = Math.min(n, Math.max(1, effSlot)) - 1;
  return ((((effZero - dayIndex) % n) + n) % n) + 1;
}

export function groupTargetTextForSlot(g, dateIso, slotPos) {
  const dayIndex = daysBetweenIso(g.startDateIso || dateIso, dateIso);
  const totalSlots = groupEffectiveSlots(g);
  const safeSlot = Math.min(totalSlots, Math.max(1, slotPos));
  if (isGroupFlexible(g)) {
    return formatFlexibleRange(dayIndex, g.totalParts, groupTargetDays(g), totalSlots, safeSlot);
  }
  return formatFixedRange(dayIndex, g.totalParts, totalSlots, g.dailyQuota, safeSlot);
}

export function groupTargetTextForDate(g, dateIso, userId) {
  return groupTargetTextForSlot(g, dateIso, groupEffectiveSlotForUser(g, dateIso, userId));
}

export function parseAllParts(rangeText, maxPart, fallbackQuota = 1) {
  const res = [];
  const segs = String(rangeText || '').split(',').map((s) => s.trim()).filter(Boolean);
  for (const seg of segs) {
    const nums = (seg.match(/\d+/g) || []).map(Number);
    if (nums.length >= 2) {
      const s = Math.min(maxPart, Math.max(1, nums[0]));
      const e = Math.min(maxPart, Math.max(s, nums[1]));
      for (let n = s; n <= e; n++) res.push(n);
    } else if (nums.length === 1) {
      res.push(Math.min(maxPart, Math.max(1, nums[0])));
    }
  }
  if (!res.length) {
    const end = Math.min(maxPart, Math.max(1, fallbackQuota));
    for (let n = 1; n <= end; n++) res.push(n);
  }
  return [...new Set(res)];
}

export function hizbStartPage(h) {
  return (Math.min(120, Math.max(1, h)) - 1) * 5 + 1;
}

export function hizbEndPage(h) {
  const clamped = Math.min(120, Math.max(1, h));
  return clamped === 120 ? 604 : Math.min(clamped * 5, 604);
}

export function buildGuideSlice(kind, rawStart, rawEnd, explicitParts = [], rawRangeLabel = null) {
  if (kind === 'CEVSEN') {
    const s = Math.min(100, Math.max(1, rawStart));
    const e = Math.min(100, Math.max(s, rawEnd));
    const parts = explicitParts.length ? explicitParts : Array.from({ length: e - s + 1 }, (_, i) => s + i);
    const label = rawRangeLabel && rawRangeLabel.includes(',')
      ? `${rawRangeLabel}. Bâb`
      : (s === e ? `${s}. Bâb` : `${s}–${e}. Bâb`);
    const hasClosingDua = parts.includes(100);
    return {
      kind,
      title: 'Cevşen-ül Kebir',
      assignmentHeadline: label,
      detailSubtitle: hasClosingDua
        ? `${parts.length} Bâb + Hatime (Kapanış) Duası`
        : `${parts.length} Bâb · Her bâb 10 Esma-i Hüsna ve dua`,
      startPart: parts[0] || s,
      endPart: parts[parts.length - 1] || e,
      totalParts: 100,
      babNumbers: parts,
      includesClosingDua: hasClosingDua
    };
  }
  if (kind === 'QURAN_JUZ') {
    const s = Math.min(30, Math.max(1, rawStart));
    const e = Math.min(30, Math.max(s, rawEnd));
    const startMeta = QURAN_JUZ_LIST[s - 1];
    const endMeta = QURAN_JUZ_LIST[e - 1];
    const hizbs = [];
    for (let juz = s; juz <= e; juz++) {
      for (let q = 1; q <= 4; q++) {
        const gH = (juz - 1) * 4 + q;
        hizbs.push(`${juz}. Cüz · ${q}. Hizb (Sayfa ${hizbStartPage(gH)}–${hizbEndPage(gH)})`);
      }
    }
    return {
      kind,
      title: "Kur'an-ı Kerim",
      assignmentHeadline: s === e ? `${s}. Cüz` : `${s}–${e}. Cüz`,
      detailSubtitle: '30 Cüz · Her cüz 4 hizb (20 sayfa)',
      startPart: s,
      endPart: e,
      totalParts: 30,
      mushafPageRange: `Sayfa ${startMeta.startPage} – ${endMeta.endPage}`,
      surahSummary: `${startMeta.startSurah} → ${endMeta.endSurah}`,
      hizbBreakdown: hizbs
    };
  }
  const s = Math.min(120, Math.max(1, rawStart));
  const e = Math.min(120, Math.max(s, rawEnd));
  const sJuz = Math.floor((s - 1) / 4) + 1;
  const eJuz = Math.floor((e - 1) / 4) + 1;
  const sQ = ((s - 1) % 4) + 1;
  const startMeta = QURAN_JUZ_LIST[sJuz - 1];
  const endMeta = QURAN_JUZ_LIST[eJuz - 1];
  const hizbs = [];
  for (let h = s; h <= e; h++) {
    const j = Math.floor((h - 1) / 4) + 1;
    const q = ((h - 1) % 4) + 1;
    hizbs.push(`${j}. Cüz · ${q}. Hizb (Sayfa ${hizbStartPage(h)}–${hizbEndPage(h)})`);
  }
  return {
    kind,
    title: "Kur'an-ı Kerim",
    assignmentHeadline: s === e ? `${sJuz}. Cüz · ${sQ}. Hizb` : `${s}–${e}. Hizb`,
    detailSubtitle: '120 Hizb · Her hizb 5 sayfa',
    startPart: s,
    endPart: e,
    totalParts: 120,
    mushafPageRange: `Sayfa ${hizbStartPage(s)} – ${hizbEndPage(e)}`,
    surahSummary: `${startMeta.startSurah} → ${endMeta.endSurah}`,
    hizbBreakdown: hizbs
  };
}

export function buildGuideForGroup(g, dateIso, userId, slotOverride = null) {
  const kind = detectPresetKind(`${groupDisplayTitle(g)} ${groupDisplayUnit(g)} ${g.itemName || ''}`, Number(g.totalParts));
  if (!kind) return null;
  const rangeText = slotOverride != null
    ? groupTargetTextForSlot(g, dateIso, slotOverride)
    : groupTargetTextForDate(g, dateIso, userId);
  const maxPart = kind === 'CEVSEN' ? 100 : (kind === 'QURAN_JUZ' ? 30 : 120);
  const parts = parseAllParts(rangeText, maxPart, Number(g.dailyQuota) || 1);
  return buildGuideSlice(kind, parts[0] || 1, parts[parts.length - 1] || 1, parts, rangeText);
}

export function buildGuideForPersonal(tracker, completedCountSoFar = 0) {
  const kind = detectPresetKind(tracker.itemName);
  if (!kind) return null;
  const quota = Math.max(1, Number(tracker.targetAmount) || 1);
  const total = kind === 'CEVSEN' ? 100 : (kind === 'QURAN_JUZ' ? 30 : 120);
  const offset = (Math.max(0, completedCountSoFar) * quota) % total;
  const start = offset + 1;
  const end = Math.min(start + quota - 1, total);
  const parts = Array.from({ length: end - start + 1 }, (_, i) => start + i);
  return buildGuideSlice(kind, start, end, parts, null);
}

export function extractInviteCode(raw) {
  if (!raw) return null;
  const trimmed = String(raw).trim();
  const linkMatch = trimmed.match(/(?:join\/|[?&]join=|[?&]code=)([A-Za-z0-9]{6,12})/i);
  if (linkMatch) return linkMatch[1].toUpperCase();
  const clean = trimmed.toUpperCase().replace(/[^A-Z0-9]/g, '');
  if (clean.length >= 6 && clean.length <= 12) return clean;
  return null;
}

export function generateInviteCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = '';
  for (let i = 0; i < 6; i++) {
    out += chars[Math.floor(Math.random() * chars.length)];
  }
  return out;
}

export function createDefaultCustomization() {
  return {
    app: 'Okudum',
    themeMode: 'LIGHT',
    secondaryTone: 'MINT',
    gradientEnabled: true,
    blurLength: 6,
    blurStrength: 5,
    light: {
      primaryBg: null,
      secondaryBg: '#FFEFEF',
      primaryText: null,
      secondaryText: null,
      completedRing: '#53E182',
      completedBox: '#A3FBBD',
      boxes: {
        header: { widthPercent: 100, heightScale: 100, cornerRadiusDp: 20, offsetY: 0, spacingDp: 10, bgColor: '#FFF2F2' },
        info: { widthPercent: 100, heightScale: 100, cornerRadiusDp: 20, offsetY: 0, spacingDp: 10, bgColor: '#FFF2F2' },
        calendar: { widthPercent: 100, heightScale: 62, cornerRadiusDp: 32, offsetY: 0, spacingDp: 10, bgColor: '#FFF2F2' },
        groupCards: { widthPercent: 100, heightScale: 100, cornerRadiusDp: 48, offsetY: 0, spacingDp: 10, bgColor: '#FFF2F2' },
        memberCards: { widthPercent: 100, heightScale: 110, cornerRadiusDp: 48, offsetY: 0, spacingDp: 10, bgColor: '#FFF2F2' },
        action: { widthPercent: 100, heightScale: 100, cornerRadiusDp: 32, offsetY: 0, spacingDp: 10, bgColor: '#FFF2F2' }
      }
    },
    dark: {
      primaryBg: null,
      secondaryBg: '#05062A',
      primaryText: null,
      secondaryText: null,
      completedRing: '#4ADE80',
      completedBox: '#5CCC82',
      boxes: {
        header: { widthPercent: 100, heightScale: 100, cornerRadiusDp: 32, offsetY: 0, spacingDp: 10, bgColor: '#050728' },
        info: { widthPercent: 100, heightScale: 100, cornerRadiusDp: 32, offsetY: 0, spacingDp: 10, bgColor: '#050728' },
        calendar: { widthPercent: 100, heightScale: 62, cornerRadiusDp: 32, offsetY: 0, spacingDp: 10, bgColor: '#050728' },
        groupCards: { widthPercent: 100, heightScale: 110, cornerRadiusDp: 48, offsetY: 0, spacingDp: 10, bgColor: '#050728' },
        memberCards: { widthPercent: 100, heightScale: 110, cornerRadiusDp: 48, offsetY: 0, spacingDp: 10, bgColor: '#050728' },
        action: { widthPercent: 100, heightScale: 100, cornerRadiusDp: 32, offsetY: 0, spacingDp: 10, bgColor: '#050728' }
      }
    }
  };
}
