/**
 * Okudum Web — Main SPA Controller
 * Features: Unified Home List, Personal & Group Tracking (Fixed + Flexible Modes),
 * Weekly/Monthly Sticky Calendar with Progressive Blur, Member Slot Rotation & Reorder,
 * Full-screen Cevşen & Kur'an Reader, Live Visual Customizer, and Optional Firebase Live Sync.
 */
import {
  GROUP_PRESETS,
  MONTHS_TR,
  WEEKDAYS_SHORT_TR,
  addDaysIso,
  buildGuideForGroup,
  buildGuideForPersonal,
  extractInviteCode,
  formatFriendlyDate,
  getMonthGridDates,
  getWeekDates,
  groupBasePosFromEffectiveSlot,
  groupDisplayTitle,
  groupDisplayUnit,
  groupEffectiveSlotForBase,
  groupEffectiveSlotForUser,
  groupEffectiveSlots,
  groupPositionForUser,
  groupTargetDays,
  groupTargetTextForDate,
  groupTargetTextForSlot,
  isGroupFlexible,
  parseIsoDate,
  todayIso
} from './presets.js';
import {
  FirebaseSyncBridge,
  createGuestUserId,
  loadCustomization,
  loadFirebaseConfig,
  loadLocalState,
  makeNewGroupPayload,
  saveCustomization,
  saveFirebaseConfig,
  saveLocalState
} from './storage.js';
import { ReadingGuideController } from './reader.js';
import { CustomizerStudioController, applyCustomizationToDom, resolveIsDark } from './customizer.js';

const appRoot = document.getElementById('app-root');
const readerRoot = document.getElementById('reader-root');
const sheetRoot = document.getElementById('sheet-root');
const customizerRoot = document.getElementById('customizer-root');
const toastRoot = document.getElementById('toast-root');

function escapeHtml(s) {
  return String(s || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function showToast(msg) {
  const el = document.createElement('div');
  el.className = 'toast-pill';
  el.textContent = msg;
  toastRoot.appendChild(el);
  setTimeout(() => el.remove(), 2600);
}

const ICONS = {
  back: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"><path d="M19 12H5"/><path d="M12 19l-7-7 7-7"/></svg>',
  settings: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.0" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
  palette: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><circle cx="13.5" cy="6.5" r=".5" fill="currentColor"/><circle cx="17.5" cy="10.5" r=".5" fill="currentColor"/><circle cx="8.5" cy="7.5" r=".5" fill="currentColor"/><circle cx="6.5" cy="12.5" r=".5" fill="currentColor"/><path d="M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.9 0 1.6-.7 1.6-1.6 0-.4-.2-.8-.4-1.1-.3-.3-.4-.7-.4-1.1 0-.9.7-1.6 1.6-1.6H16c3.3 0 6-2.7 6-6 0-4.9-4.5-8.6-10-8.6z"/></svg>',
  plus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>',
  book: '<svg viewBox="0 0 24 24" fill="none"><path d="M2.8 5.3H3.9V15.5C3.9 16.5 4.5 17 5.5 17C7.9 17 10.4 17.1 12 18.4C13.6 17.1 16.1 17 18.5 17C19.5 17 20.1 16.5 20.1 15.5V5.3H21.2C21.8 5.3 22.2 5.7 22.2 6.3V17.4C22.2 18 21.8 18.5 21.1 18.5H14.8C13.8 19.9 10.2 19.9 9.2 18.5H2.9C2.2 18.5 1.8 18 1.8 17.4V6.3C1.8 5.7 2.2 5.3 2.8 5.3Z" fill="currentColor" fill-opacity="0.36"/><path d="M5.9 3.2C8.7 3.3 11.45 4.7 11.45 7.1V16.9C10.1 15.8 7.8 15.6 5.9 15.6C5.2 15.6 4.9 15.2 4.9 14.5V4.2C4.9 3.5 5.3 3.2 5.9 3.2Z" fill="currentColor" fill-opacity="0.96"/><path d="M18.1 3.2C15.3 3.3 12.55 4.7 12.55 7.1V16.9C13.9 15.8 16.2 15.6 18.1 15.6C18.8 15.6 19.1 15.2 19.1 14.5V4.2C19.1 3.5 18.7 3.2 18.1 3.2Z" fill="currentColor" fill-opacity="0.96"/><path d="M14.7 15.8H16.1V22.2L15.4 21.45L14.7 22.2Z" fill="currentColor" fill-opacity="0.66"/></svg>',
  check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>',
  close: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.8" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>',
  share: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/></svg>',
  edit: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>',
  trash: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/></svg>',
  moreVert: '<svg viewBox="0 0 24 24" fill="currentColor"><circle cx="12" cy="5" r="1.8"/><circle cx="12" cy="12" r="1.8"/><circle cx="12" cy="19" r="1.8"/></svg>',
  dragHandle: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><line x1="5" y1="9.5" x2="19" y2="9.5"/><line x1="5" y1="14.5" x2="19" y2="14.5"/></svg>',
  link: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/></svg>',
  sparkles: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9L12 3z"/><path d="M19 15l.9 2.1L22 18l-2.1.9L19 21l-.9-2.1L16 18l2.1-.9L19 15z"/></svg>',
  tune: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round"><line x1="4" y1="7" x2="20" y2="7"/><circle cx="9" cy="7" r="2.2" fill="currentColor"/><line x1="4" y1="17" x2="20" y2="17"/><circle cx="15" cy="17" r="2.2" fill="currentColor"/></svg>'
};

const WEEKDAY_INITIALS_TR = ['P', 'S', 'Ç', 'P', 'C', 'C', 'P'];

function formatTrackerDetailTitle(itemName) {
  const trimmed = String(itemName || '').trim();
  if (!trimmed) return 'Okuma Takibi';
  const lower = trimmed.toLocaleLowerCase('tr-TR');
  if (lower.endsWith('takibi') || lower.endsWith('takip')) {
    return trimmed.charAt(0).toLocaleUpperCase('tr-TR') + trimmed.slice(1);
  }
  if (lower.includes('cevşen') || lower.includes('cevsen')) return 'Cevşen Takibi';
  if (lower.includes("kur'an") || lower.includes('kuran') || lower.includes('cüz') || lower.includes('hizb')) return "Kur'an Takibi";
  if (lower.includes('kitap')) return 'Kitap Takibi';
  if (lower.includes('risale')) return 'Risale Takibi';
  return `${trimmed.charAt(0).toLocaleUpperCase('tr-TR') + trimmed.slice(1)} Takibi`;
}

// ==================== APP STATE ====================
const state = {
  guestUid: createGuestUserId(),
  cloudUser: null,
  data: loadLocalState(),
  customization: loadCustomization(),
  route: { screen: 'home', type: null, id: null },
  selectedDateIso: todayIso(),
  calendarExpanded: false,
  calendarMonthCursor: parseIsoDate(todayIso())
};

function currentUid() {
  return state.cloudUser?.uid || state.guestUid;
}

function currentDisplayName() {
  return state.cloudUser?.displayName || state.data.displayName || 'Okuyucu';
}

function persistLocal() {
  if (!state.cloudUser) {
    saveLocalState(state.data);
  }
}

const readerCtrl = new ReadingGuideController(readerRoot, sheetRoot, showToast);
const customizerCtrl = new CustomizerStudioController(
  customizerRoot,
  () => state.customization,
  (next) => { state.customization = next; },
  showToast
);

const firebaseBridge = new FirebaseSyncBridge(
  (event) => {
    if (event.type === 'personalTrackers') state.data.personalTrackers = event.data;
    else if (event.type === 'personalCompletions') state.data.personalCompletions = event.data;
    else if (event.type === 'groups') state.data.groups = event.data;
    else if (event.type === 'groupDay') {
      state.data.groupDays[`${event.groupId}_${event.dateIso}`] = event.data;
    }
    renderApp();
  },
  (user) => {
    state.cloudUser = user;
    if (!user) {
      state.data = loadLocalState();
    } else {
      showToast(`Hoş geldiniz, ${user.displayName || 'Okuyucu'}`);
    }
    renderApp();
  },
  (err) => {
    showToast(err?.message || 'Firebase bağlantı hatası.');
  }
);

// ==================== HELPERS ====================
function getPersonalCompletedDates(trackerId) {
  return new Set(
    state.data.personalCompletions
      .filter((c) => c.trackerId === trackerId)
      .map((c) => c.dateIso)
  );
}

function getGroupCompletedUids(group, dateIso) {
  const dayDoc = state.data.groupDays[`${group.id}_${dateIso}`];
  const set = new Set(dayDoc?.completedUids || []);
  const lastMap = group.memberLastCompletedIso || {};
  Object.entries(lastMap).forEach(([uid, iso]) => {
    if (iso === dateIso) set.add(uid);
  });
  const members = new Set(group.memberUids || []);
  if (members.size) {
    return new Set([...set].filter((uid) => members.has(uid)));
  }
  return set;
}

function getUnifiedHomeItems() {
  const items = [
    ...state.data.groups.map((g) => ({ kind: 'group', id: g.id, item: g })),
    ...state.data.personalTrackers.map((p) => ({ kind: 'personal', id: p.id, item: p }))
  ];
  const order = state.data.orderIds || [];
  items.sort((a, b) => {
    const ia = order.indexOf(a.id);
    const ib = order.indexOf(b.id);
    if (ia === -1 && ib === -1) return 0;
    if (ia === -1) return 1;
    if (ib === -1) return -1;
    return ia - ib;
  });
  return items;
}

function moveHomeItem(id, delta) {
  const items = getUnifiedHomeItems().map((x) => x.id);
  const idx = items.indexOf(id);
  const nextIdx = idx + delta;
  if (idx < 0 || nextIdx < 0 || nextIdx >= items.length) return;
  [items[idx], items[nextIdx]] = [items[nextIdx], items[idx]];
  state.data.orderIds = items;
  persistLocal();
  renderApp();
}

function svgProgressRing(fraction, labelHtml, { isGreenCard = false, isPersonal = false, size = 56, strokeW = 4.6 } = {}) {
  const r = (size - strokeW) / 2;
  const circ = 2 * Math.PI * r;
  const clamped = Math.min(1, Math.max(0, fraction));
  const dash = circ * (1 - clamped);
  const trackColor = isGreenCard
    ? 'color-mix(in srgb, var(--completed-text) 24%, transparent)'
    : 'var(--ring-track)';
  const strokeColor = isGreenCard ? 'var(--completed-text)' : 'var(--completed-ring)';
  const textColor = isGreenCard
    ? 'var(--completed-text)'
    : (clamped > 0 && !isPersonal ? 'var(--completed-ring)' : 'var(--primary-text)');
  return `
    <div class="ring-wrap" style="width:${size}px;height:${size}px;">
      <svg viewBox="0 0 ${size} ${size}">
        <circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="${trackColor}" stroke-width="${strokeW}" />
        ${clamped > 0.005 ? `<circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="${strokeColor}" stroke-width="${strokeW}" stroke-linecap="round" stroke-dasharray="${circ.toFixed(1)}" stroke-dashoffset="${dash.toFixed(1)}" />` : ''}
      </svg>
      <span class="ring-label ${isPersonal ? 'is-personal' : ''}" style="color:${textColor};">${labelHtml}</span>
    </div>
  `;
}

/**
 * Android-inspired Okudum pill-to-ring morph + curved Bezier flight onto the target calendar cell
 * followed by a crisp arrival ripple pulse on the landed day node.
 */
function launchOkudumFlight(buttonEl, targetDateIso, { isGroup = false, onLanded }) {
  const targetCell = appRoot.querySelector(`[data-cal-iso="${targetDateIso}"]`);
  if (!buttonEl || !targetCell) {
    onLanded();
    return;
  }

  const startRect = buttonEl.getBoundingClientRect();
  const endRect = targetCell.getBoundingClientRect();
  const startX = startRect.left + startRect.width / 2;
  const startY = startRect.top + startRect.height / 2;
  const endX = endRect.left + endRect.width / 2;
  const endY = endRect.top + endRect.height / 2;
  const targetSize = Math.max(36, Math.min(44, endRect.width));
  const dayNum = parseIsoDate(targetDateIso).getDate();

  const styles = getComputedStyle(document.documentElement);
  const accentColor = isGroup
    ? styles.getPropertyValue('--completed-ring').trim() || '#53E182'
    : styles.getPropertyValue('--button-accent').trim() || '#000000';
  const onAccent = isGroup
    ? styles.getPropertyValue('--completed-text').trim() || '#0B421F'
    : styles.getPropertyValue('--on-button-accent').trim() || '#FFFFFF';

  const flyer = document.createElement('div');
  flyer.className = 'okudum-flight-node';
  flyer.style.left = `${startX}px`;
  flyer.style.top = `${startY}px`;
  flyer.style.width = `${startRect.width}px`;
  flyer.style.height = `${startRect.height}px`;
  flyer.style.background = accentColor;
  flyer.style.color = onAccent;
  flyer.innerHTML = `<span class="flight-pill-text">Okudum</span><span class="flight-day-text" style="color:${accentColor};">${dayNum}</span>`;
  document.body.appendChild(flyer);

  buttonEl.style.opacity = '0';
  buttonEl.style.pointerEvents = 'none';

  const morphMs = 260;
  const flightMs = 440;
  const totalMs = morphMs + flightMs;
  const t0 = performance.now();

  const easeOutCubic = (t) => 1 - Math.pow(1 - t, 3);
  const easeFlight = (t) => 1 - Math.pow(1 - t, 2.4);

  const tick = (now) => {
    const elapsed = now - t0;
    const morphT = Math.min(1, elapsed / morphMs);
    const easedMorph = easeOutCubic(morphT);

    const w = startRect.width + (targetSize - startRect.width) * easedMorph;
    const h = startRect.height + (targetSize - startRect.height) * easedMorph;
    flyer.style.width = `${w}px`;
    flyer.style.height = `${h}px`;

    // Hollow out pill into a thick ring as morph completes
    const borderW = (h / 2) + (4.4 - h / 2) * easedMorph;
    if (easedMorph > 0.12) {
      flyer.style.background = 'transparent';
      flyer.style.boxShadow = `inset 0 0 0 ${Math.max(4.4, borderW).toFixed(1)}px ${accentColor}`;
    }

    const pillTxt = flyer.querySelector('.flight-pill-text');
    const dayTxt = flyer.querySelector('.flight-day-text');
    if (pillTxt) pillTxt.style.opacity = String(Math.max(0, 1 - morphT * 2.6));
    if (dayTxt) dayTxt.style.opacity = isGroup ? '0' : String(Math.max(0, (morphT - 0.45) / 0.55));

    if (elapsed > morphMs * 0.72) {
      const fT = Math.min(1, (elapsed - morphMs * 0.72) / flightMs);
      const ef = easeFlight(fT);
      const arcX = Math.sin(ef * Math.PI) * 18;
      const curX = startX + (endX - startX) * ef + arcX;
      const curY = startY + (endY - startY) * ef;
      const lift = 1 + Math.sin(ef * Math.PI) * 0.12;
      flyer.style.left = `${curX}px`;
      flyer.style.top = `${curY}px`;
      flyer.style.transform = `translate(-50%, -50%) scale(${lift.toFixed(3)})`;
    }

    if (elapsed < totalMs) {
      requestAnimationFrame(tick);
    } else {
      flyer.remove();
      onLanded();
      requestAnimationFrame(() => {
        const landed = appRoot.querySelector(`[data-cal-iso="${targetDateIso}"]`);
        if (landed) {
          landed.classList.add('is-arrival-pulse');
          setTimeout(() => landed.classList.remove('is-arrival-pulse'), 520);
        }
      });
    }
  };
  requestAnimationFrame(tick);
}

// ==================== MUTATIONS ====================
async function togglePersonalCompletion(tracker, dateIso) {
  const existing = state.data.personalCompletions.find(
    (c) => c.trackerId === tracker.id && c.dateIso === dateIso
  );
  const nextCompleted = !existing;
  if (nextCompleted) {
    state.data.personalCompletions.push({
      id: `${tracker.id}_${dateIso}`,
      trackerId: tracker.id,
      dateIso
    });
  } else {
    state.data.personalCompletions = state.data.personalCompletions.filter(
      (c) => !(c.trackerId === tracker.id && c.dateIso === dateIso)
    );
  }
  persistLocal();
  renderApp();
  if (state.cloudUser) {
    try {
      await firebaseBridge.setPersonalCompletion(tracker.id, dateIso, nextCompleted);
    } catch (err) {
      showToast(err?.message || 'Kaydedilemedi.');
    }
  }
}

async function toggleGroupCompletion(group, dateIso, forceState = null) {
  const uid = currentUid();
  const key = `${group.id}_${dateIso}`;
  const day = state.data.groupDays[key] || { dateIso, completedUids: [], completedNames: {} };
  const currentlyDone = getGroupCompletedUids(group, dateIso).has(uid);
  const nextDone = forceState !== null ? forceState : !currentlyDone;

  const set = new Set(day.completedUids || []);
  if (nextDone) set.add(uid);
  else set.delete(uid);

  state.data.groupDays[key] = {
    dateIso,
    completedUids: [...set],
    completedNames: { ...(day.completedNames || {}), [uid]: currentDisplayName() }
  };

  if (dateIso === todayIso()) {
    group.memberLastCompletedIso = {
      ...(group.memberLastCompletedIso || {}),
      [uid]: nextDone ? dateIso : ''
    };
  }
  persistLocal();
  renderApp();
  if (state.cloudUser) {
    try {
      await firebaseBridge.setGroupDayCompletion(group, dateIso, nextDone);
    } catch (err) {
      showToast(err?.message || 'Gün durumu kaydedilemedi.');
    }
  }
}

async function createPersonalTracker({ targetAmount, itemName }) {
  const tracker = {
    id: 'per_' + Date.now().toString(36),
    targetAmount: Math.max(1, Number(targetAmount) || 1),
    itemName: itemName.trim(),
    active: true,
    enabled: true,
    startDateIso: todayIso()
  };
  state.data.personalTrackers.push(tracker);
  persistLocal();
  if (state.cloudUser) await firebaseBridge.savePersonalTracker(tracker);
  showToast('Takip oluşturuldu.');
  renderApp();
}

async function createGroupTracker(opts) {
  const group = makeNewGroupPayload({
    ...opts,
    userId: currentUid(),
    displayName: currentDisplayName()
  });
  state.data.groups.push(group);
  persistLocal();
  if (state.cloudUser) await firebaseBridge.saveGroup(group);
  showToast(`${group.title} oluşturuldu.`);
  openDetail('group', group.id);
}

async function swapGroupSlot(group, memberUid, delta, dateIso) {
  const totalSlots = groupEffectiveSlots(group);
  const curEff = groupEffectiveSlotForUser(group, dateIso, memberUid);
  const targetEff = curEff + delta;
  if (targetEff < 1 || targetEff > totalSlots) return;

  // Check if another member occupies targetEff on dateIso
  const otherUid = (group.memberUids || []).find(
    (u) => u !== memberUid && groupEffectiveSlotForUser(group, dateIso, u) === targetEff
  );
  const newPositions = { ...(group.memberPositions || {}) };
  newPositions[memberUid] = groupBasePosFromEffectiveSlot(group, targetEff, dateIso);
  if (otherUid) {
    newPositions[otherUid] = groupBasePosFromEffectiveSlot(group, curEff, dateIso);
  }
  group.memberPositions = newPositions;
  persistLocal();
  renderApp();
  if (state.cloudUser) await firebaseBridge.saveGroup(group);
}

// ==================== NAVIGATION ====================
function openHome() {
  state.route = { screen: 'home', type: null, id: null };
  renderApp();
}

function openDetail(type, id) {
  state.route = { screen: 'detail', type, id };
  state.selectedDateIso = todayIso();
  state.calendarMonthCursor = parseIsoDate(todayIso());
  if (type === 'group' && state.cloudUser) {
    firebaseBridge.observeGroupDay(id, state.selectedDateIso);
  }
  renderApp();
}

// ==================== RENDERING ====================
function renderApp() {
  if (state.route.screen === 'detail') {
    if (state.route.type === 'group') {
      const g = state.data.groups.find((x) => x.id === state.route.id);
      if (g) return renderGroupDetail(g);
    } else if (state.route.type === 'personal') {
      const p = state.data.personalTrackers.find((x) => x.id === state.route.id);
      if (p) return renderPersonalDetail(p);
    }
    state.route = { screen: 'home', type: null, id: null };
  }
  renderHome();
}

function renderHome() {
  const today = todayIso();
  const uid = currentUid();
  const items = getUnifiedHomeItems();

  let listHtml = '';
  if (!items.length) {
    listHtml = `
      <section class="empty-state">
        <div class="empty-icon">${ICONS.book}</div>
        <h2>Henüz takibiniz yok</h2>
        <p>Sağ alttaki + butonuna dokunarak tek kişilik veya toplu takip oluşturun.</p>
        <div class="quick-preset-row">
          <button class="pill-btn pill-btn-primary" id="quick-custom-btn">Yeni takip ekle</button>
        </div>
      </section>
    `;
  } else {
    listHtml = `<div class="content-stack" id="home-tracker-list">`;
    items.forEach(({ kind, id, item }, idx) => {
      if (kind === 'group') {
        const g = item;
        const doneUids = getGroupCompletedUids(g, today);
        const totalSlots = groupEffectiveSlots(g);
        const myDone = doneUids.has(uid);
        const allDone = doneUids.size >= totalSlots && totalSlots > 0;
        const cardIsGreen = myDone || allDone;
        const rangeText = groupTargetTextForDate(g, today, uid);
        const unit = groupDisplayUnit(g);
        const guide = buildGuideForGroup(g, today, uid);
        const isSingle = totalSlots <= 1 && (g.memberUids?.length || 1) <= 1;
        const badge = myDone
          ? 'Okudun'
          : (isSingle ? 'Tek Kişilik' : (isGroupFlexible(g) ? `Esnek · ${groupTargetDays(g)} gün` : `${totalSlots} Kişi`));
        const ringLabel = `${doneUids.size}/${totalSlots}`;
        const frac = totalSlots > 0 ? (doneUids.size / totalSlots) : 0;

        let subtitle = `${rangeText} ${unit} · ${doneUids.size}/${totalSlots} okudu`;
        if (guide) {
          if (guide.kind === 'CEVSEN') {
            subtitle = `${guide.assignmentHeadline} · Cevşen-ül Kebir`;
          } else if (guide.kind === 'QURAN' && guide.mushafPageRange) {
            subtitle = `${guide.assignmentHeadline} · ${guide.mushafPageRange}`;
          }
        }

        listHtml += `
          <article class="tracker-card ${cardIsGreen ? 'is-completed' : ''}" data-open-kind="group" data-open-id="${g.id}">
            ${svgProgressRing(frac, escapeHtml(ringLabel), { isGreenCard: cardIsGreen, size: 56, strokeW: 4.6 })}
            <div class="tracker-body">
              <div class="tracker-head">
                <h3 class="tracker-title">${escapeHtml(groupDisplayTitle(g))}</h3>
                <span class="tracker-badge">${escapeHtml(badge)}</span>
              </div>
              <p class="tracker-sub">${escapeHtml(subtitle)}</p>
            </div>
            <div class="card-menu-wrap">
              <button class="icon-btn-plain" data-card-menu-btn="group:${g.id}" aria-label="Diğer seçenekler" style="width:36px;height:36px;min-width:36px;min-height:36px;">${ICONS.moreVert}</button>
              <div class="card-menu-dropdown hidden" data-card-menu="group:${g.id}">
                ${g.inviteCode ? `<button class="card-menu-item" data-menu-share="${g.id}">${ICONS.share}<span>Davet Bağlantısını Paylaş</span></button>` : ''}
                <button class="card-menu-item" data-menu-edit-group="${g.id}">${ICONS.edit}<span>Grup Ayarları</span></button>
                ${items.length > 1 && idx > 0 ? `<button class="card-menu-item" data-move-id="${id}" data-move-dir="-1"><span>↑ Yukarı Taşı</span></button>` : ''}
                ${items.length > 1 && idx < items.length - 1 ? `<button class="card-menu-item" data-move-id="${id}" data-move-dir="1"><span>↓ Aşağı Taşı</span></button>` : ''}
                <button class="card-menu-item is-danger" data-menu-del-group="${g.id}">${ICONS.trash}<span>Gruptan Çık</span></button>
              </div>
            </div>
          </article>
        `;
      } else {
        const p = item;
        const doneDates = getPersonalCompletedDates(p.id);
        const doneToday = doneDates.has(today);
        const ringInner = doneToday
          ? `<span style="width:22px;height:22px;display:inline-flex;">${ICONS.check}</span>`
          : escapeHtml(String(p.targetAmount));
        listHtml += `
          <article class="tracker-card ${doneToday ? 'is-completed' : ''}" data-open-kind="personal" data-open-id="${p.id}">
            ${svgProgressRing(doneToday ? 1 : 0, ringInner, { isGreenCard: doneToday, isPersonal: true, size: 54, strokeW: 4.5 })}
            <div class="tracker-body">
              <div class="tracker-head">
                <h3 class="tracker-title">${escapeHtml(p.itemName)}</h3>
                <span class="tracker-badge">Tek Kişilik</span>
              </div>
              <p class="tracker-sub">${doneToday ? 'Okudun · ' : ''}Günlük ${escapeHtml(String(p.targetAmount))} ${escapeHtml(p.itemName)}</p>
            </div>
            <div class="card-menu-wrap">
              <button class="icon-btn-plain" data-card-menu-btn="personal:${p.id}" aria-label="Diğer seçenekler" style="width:36px;height:36px;min-width:36px;min-height:36px;">${ICONS.moreVert}</button>
              <div class="card-menu-dropdown hidden" data-card-menu="personal:${p.id}">
                ${items.length > 1 && idx > 0 ? `<button class="card-menu-item" data-move-id="${id}" data-move-dir="-1"><span>↑ Yukarı Taşı</span></button>` : ''}
                ${items.length > 1 && idx < items.length - 1 ? `<button class="card-menu-item" data-move-id="${id}" data-move-dir="1"><span>↓ Aşağı Taşı</span></button>` : ''}
                <button class="card-menu-item is-danger" data-menu-del-personal="${p.id}">${ICONS.trash}<span>Sil</span></button>
              </div>
            </div>
          </article>
        `;
      }
    });
    if (items.length > 1) {
      listHtml += `<p class="reorder-hint">Sırayı değiştirmek için basılı tutup sürükle</p>`;
    }
    listHtml += `</div>`;
  }

  appRoot.innerHTML = `
    <header class="top-bar">
      <div class="top-bar-left">
        <h1 class="app-title">Okudum</h1>
      </div>
      <div class="top-bar-actions">
        <button class="icon-btn-plain" id="open-settings-btn" aria-label="Ayarlar" title="Ayarlar">${ICONS.settings}</button>
      </div>
    </header>
    ${listHtml}
    <button class="fab-btn" id="fab-add-btn" aria-label="Yeni takip ekle">${ICONS.plus}</button>
  `;

  appRoot.querySelector('#open-settings-btn')?.addEventListener('click', () => openSettingsSheet());
  appRoot.querySelector('#fab-add-btn')?.addEventListener('click', () => openWizardSheet());
  appRoot.querySelector('#quick-custom-btn')?.addEventListener('click', () => openWizardSheet());

  const closeAllMenus = () => {
    appRoot.querySelectorAll('.card-menu-dropdown').forEach((m) => m.classList.add('hidden'));
  };

  appRoot.querySelectorAll('[data-card-menu-btn]').forEach((btn) => {
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      const key = btn.getAttribute('data-card-menu-btn');
      const menu = appRoot.querySelector(`[data-card-menu="${key}"]`);
      const wasHidden = menu?.classList.contains('hidden');
      closeAllMenus();
      if (menu && wasHidden) menu.classList.remove('hidden');
    });
  });

  appRoot.addEventListener('click', closeAllMenus);

  appRoot.querySelectorAll('[data-open-id]').forEach((card) => {
    card.addEventListener('click', (e) => {
      if (e.target.closest('button') || e.target.closest('.card-menu-wrap')) return;
      openDetail(card.getAttribute('data-open-kind'), card.getAttribute('data-open-id'));
    });
  });

  appRoot.querySelectorAll('[data-menu-share]').forEach((btn) => {
    btn.addEventListener('click', async (e) => {
      e.stopPropagation();
      closeAllMenus();
      const g = state.data.groups.find((x) => x.id === btn.getAttribute('data-menu-share'));
      if (!g) return;
      const shareUrl = `${window.location.origin}${window.location.pathname}?join=${g.inviteCode}`;
      const msg = `${groupDisplayTitle(g)} okuma grubumuza katıl!\n\n${shareUrl}\n\nDavet Kodu: ${g.inviteCode}`;
      if (navigator.share) {
        try { await navigator.share({ title: groupDisplayTitle(g), text: msg }); return; } catch (_) {}
      }
      try { await navigator.clipboard.writeText(msg); showToast(`Davet kodu kopyalandı: ${g.inviteCode}`); }
      catch (_) { showToast(`Davet Kodu: ${g.inviteCode}`); }
    });
  });

  appRoot.querySelectorAll('[data-menu-edit-group]').forEach((btn) => {
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      closeAllMenus();
      const g = state.data.groups.find((x) => x.id === btn.getAttribute('data-menu-edit-group'));
      if (g) openGroupEditSheet(g);
    });
  });

  appRoot.querySelectorAll('[data-menu-del-group]').forEach((btn) => {
    btn.addEventListener('click', async (e) => {
      e.stopPropagation();
      closeAllMenus();
      const g = state.data.groups.find((x) => x.id === btn.getAttribute('data-menu-del-group'));
      if (!g || !confirm(`"${groupDisplayTitle(g)}" grubundan ayrılmak istediğinize emin misiniz?`)) return;
      state.data.groups = state.data.groups.filter((x) => x.id !== g.id);
      persistLocal();
      if (state.cloudUser) await firebaseBridge.deleteGroup(g.id);
      showToast('Gruptan çıkıldı.');
      renderApp();
    });
  });

  appRoot.querySelectorAll('[data-menu-del-personal]').forEach((btn) => {
    btn.addEventListener('click', async (e) => {
      e.stopPropagation();
      closeAllMenus();
      const p = state.data.personalTrackers.find((x) => x.id === btn.getAttribute('data-menu-del-personal'));
      if (!p || !confirm(`"${p.itemName}" takibini silmek istediğinize emin misiniz?`)) return;
      state.data.personalTrackers = state.data.personalTrackers.filter((x) => x.id !== p.id);
      persistLocal();
      if (state.cloudUser) await firebaseBridge.deletePersonalTracker(p.id);
      showToast('Takip silindi.');
      renderApp();
    });
  });

  appRoot.querySelectorAll('[data-move-id]').forEach((btn) => {
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      closeAllMenus();
      moveHomeItem(btn.getAttribute('data-move-id'), Number(btn.getAttribute('data-move-dir')));
    });
  });
}

function renderCalendarCard(dayCompletionRatioFn, { isGroup = true, startDateIso = null } = {}) {
  const sel = state.selectedDateIso;
  const today = todayIso();
  const cursor = state.calendarMonthCursor;
  const monthLabel = `${MONTHS_TR[cursor.getMonth()]} ${cursor.getFullYear()}`;

  let cellsHtml = '';
  if (state.calendarExpanded) {
    const cells = getMonthGridDates(cursor.getFullYear(), cursor.getMonth());
    cellsHtml = cells.map(({ iso, day, inMonth }) =>
      renderDayCell(iso, day, inMonth, sel, today, dayCompletionRatioFn(iso), { isGroup, startDateIso })
    ).join('');
  } else {
    const week = getWeekDates(sel);
    cellsHtml = week.map((iso) => {
      const d = parseIsoDate(iso);
      return renderDayCell(iso, d.getDate(), true, sel, today, dayCompletionRatioFn(iso), { isGroup, startDateIso });
    }).join('');
  }

  return `
    <div class="detail-sticky-zone">
      <div class="calendar-card" id="cal-card-surface">
        <div class="cal-header">
          <button class="cal-nav-arrow" id="cal-prev-btn" aria-label="Önceki">‹</button>
          <button class="cal-month-btn" id="cal-toggle-header" aria-label="Takvimi aç/kapat">${monthLabel}</button>
          <button class="cal-nav-arrow" id="cal-next-btn" aria-label="Sonraki">›</button>
        </div>
        <div class="cal-weekdays">
          ${WEEKDAY_INITIALS_TR.map((w, i) => `<span class="${i >= 5 ? 'is-weekend' : ''}">${w}</span>`).join('')}
        </div>
        <div class="cal-grid">${cellsHtml}</div>
        <button class="cal-drag-handle-btn" id="cal-toggle-mode" aria-label="Takvim görünümünü değiştir">
          <span class="cal-drag-pill"></span>
        </button>
      </div>
      <div class="progressive-blur-skirt" aria-hidden="true">
        <div class="progressive-blur-layer l1"></div>
        <div class="progressive-blur-layer l2"></div>
        <div class="progressive-blur-layer l3"></div>
      </div>
    </div>
  `;
}

function renderDayCell(iso, dayNum, inMonth, selectedIso, today, ratio, { isGroup = true, startDateIso = null } = {}) {
  const isSelected = iso === selectedIso;
  const isToday = iso === today;
  const isFuture = iso > today;
  const isPast = iso < today;
  const clamped = isFuture ? 0 : Math.min(1, Math.max(0, ratio));
  const isFull = clamped >= 0.99;
  const isMissedPersonal = !isGroup && isPast && !isFull && (!startDateIso || iso >= startDateIso);

  const size = 38;
  const strokeW = isGroup ? 4.4 : 4.0;
  const r = (size - strokeW) / 2;
  const circ = 2 * Math.PI * r;
  const dash = circ * (1 - clamped);

  let ringHtml = '';
  if (isGroup) {
    const isActiveDay = !startDateIso || iso >= startDateIso;
    const showBase = isToday || (!isFuture && isActiveDay) || clamped > 0.01;
    const baseOpacity = isSelected ? 0.24 : 0.34;
    ringHtml = `
      <span class="cal-day-ring">
        <svg viewBox="0 0 ${size} ${size}">
          ${showBase ? `<circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="var(--muted-text)" stroke-opacity="${baseOpacity}" stroke-width="${strokeW}" />` : ''}
          ${clamped > 0.005 ? `<circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="var(--completed-ring)" stroke-width="${strokeW}" stroke-linecap="round" stroke-dasharray="${circ.toFixed(1)}" stroke-dashoffset="${dash.toFixed(1)}" />` : ''}
        </svg>
      </span>
    `;
  } else {
    if (isFull) {
      ringHtml = `
        <span class="cal-day-ring">
          <svg viewBox="0 0 ${size} ${size}">
            <circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="var(--primary-text)" stroke-width="${strokeW}" />
          </svg>
        </span>
      `;
    } else if (isMissedPersonal) {
      ringHtml = `<span class="cal-missed-x">${ICONS.close}</span>`;
    } else if (isToday) {
      ringHtml = `
        <span class="cal-day-ring">
          <svg viewBox="0 0 ${size} ${size}">
            <circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="var(--muted-text)" stroke-opacity="0.40" stroke-width="${strokeW}" />
          </svg>
        </span>
      `;
    }
  }

  const classes = [
    'cal-day-btn',
    isSelected ? 'is-selected' : '',
    isToday ? 'is-today' : '',
    isFuture ? 'is-future' : '',
    !inMonth ? 'is-outside' : '',
    clamped > 0.01 ? 'has-progress' : '',
    isGroup && isFull ? 'is-full' : ''
  ].filter(Boolean).join(' ');

  return `
    <button class="${classes}" data-cal-iso="${iso}">
      ${ringHtml}
      ${isMissedPersonal ? '' : `<span>${dayNum}</span>`}
    </button>
  `;
}

function wireCalendarEvents(groupOrNull) {
  appRoot.querySelector('#cal-prev-btn')?.addEventListener('click', () => {
    if (state.calendarExpanded) {
      state.calendarMonthCursor = new Date(state.calendarMonthCursor.getFullYear(), state.calendarMonthCursor.getMonth() - 1, 1);
    } else {
      state.selectedDateIso = addDaysIso(state.selectedDateIso, -7);
      state.calendarMonthCursor = parseIsoDate(state.selectedDateIso);
    }
    if (groupOrNull && state.cloudUser) firebaseBridge.observeGroupDay(groupOrNull.id, state.selectedDateIso);
    renderApp();
  });
  appRoot.querySelector('#cal-next-btn')?.addEventListener('click', () => {
    if (state.calendarExpanded) {
      state.calendarMonthCursor = new Date(state.calendarMonthCursor.getFullYear(), state.calendarMonthCursor.getMonth() + 1, 1);
    } else {
      state.selectedDateIso = addDaysIso(state.selectedDateIso, 7);
      state.calendarMonthCursor = parseIsoDate(state.selectedDateIso);
    }
    if (groupOrNull && state.cloudUser) firebaseBridge.observeGroupDay(groupOrNull.id, state.selectedDateIso);
    renderApp();
  });
  const toggleCal = () => {
    state.calendarExpanded = !state.calendarExpanded;
    renderApp();
  };
  appRoot.querySelector('#cal-toggle-mode')?.addEventListener('click', toggleCal);
  appRoot.querySelector('#cal-toggle-header')?.addEventListener('click', toggleCal);

  // Touch vertical swipe on calendar card to expand/collapse (matching Android drag gesture)
  const calSurface = appRoot.querySelector('#cal-card-surface');
  if (calSurface) {
    let startY = null;
    calSurface.addEventListener('touchstart', (e) => {
      startY = e.touches[0]?.clientY ?? null;
    }, { passive: true });
    calSurface.addEventListener('touchend', (e) => {
      if (startY == null) return;
      const endY = e.changedTouches[0]?.clientY ?? startY;
      const dy = endY - startY;
      startY = null;
      if (!state.calendarExpanded && dy > 28) {
        state.calendarExpanded = true;
        renderApp();
      } else if (state.calendarExpanded && dy < -28) {
        state.calendarExpanded = false;
        renderApp();
      }
    }, { passive: true });
  }

  appRoot.querySelectorAll('[data-cal-iso]').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.selectedDateIso = btn.getAttribute('data-cal-iso');
      state.calendarMonthCursor = parseIsoDate(state.selectedDateIso);
      if (groupOrNull && state.cloudUser) firebaseBridge.observeGroupDay(groupOrNull.id, state.selectedDateIso);
      renderApp();
    });
  });
}

function renderGroupDetail(group) {
  const uid = currentUid();
  const selIso = state.selectedDateIso;
  const today = todayIso();
  const totalSlots = groupEffectiveSlots(group);
  const doneUids = getGroupCompletedUids(group, selIso);
  const myDone = doneUids.has(uid);
  const myRange = groupTargetTextForDate(group, selIso, uid);
  const unit = groupDisplayUnit(group);
  const guide = buildGuideForGroup(group, selIso, uid);
  const isPast = selIso < today;
  const minimalRange = unit ? `${myRange} ${unit}` : myRange;
  const isSinglePerson = totalSlots <= 1 && (group.memberUids?.length || 1) <= 1;

  // Build ordered slots 1..totalSlots
  const slotOwnerMap = new Map();
  (group.memberUids || []).forEach((mUid) => {
    const effSlot = groupEffectiveSlotForBase(group, groupPositionForUser(group, mUid), selIso);
    if (!slotOwnerMap.has(effSlot)) slotOwnerMap.set(effSlot, mUid);
  });

  let bodyHtml = '';
  if (isSinglePerson) {
    bodyHtml = `
      <section class="personal-centerpiece">
        <div class="open-book-emblem" style="opacity:${myDone ? '0.92' : '1'};">${ICONS.book}</div>
        <div class="personal-target-row">
          <span class="personal-target-num" style="font-size:24px;">${escapeHtml(minimalRange)}</span>
        </div>
        ${isGroupFlexible(group) ? `<p class="personal-monthly-summary">Esnek · ${groupTargetDays(group)} gün</p>` : ''}
        <button class="personal-guide-pill" id="single-share-invite-btn" style="height:44px;font-size:13px;">
          <span style="width:16px;height:16px;display:inline-flex;">${ICONS.share}</span>
          <span>Bağlantı paylaşarak kişi ekle</span>
        </button>
      </section>
    `;
  } else {
    let rosterHtml = '';
    for (let slot = 1; slot <= totalSlots; slot++) {
      const mUid = slotOwnerMap.get(slot) || null;
      const isMe = mUid === uid;
      const isDone = mUid ? doneUids.has(mUid) : false;
      const isMissed = Boolean(mUid && !isDone && isPast);
      const rawName = mUid
        ? ((group.memberNames && group.memberNames[mUid]) || 'Okuyucu')
        : `${slot}. Kişi`;
      const displayName = isMe ? `${rawName} (Sen)` : rawName;
      const slotRange = groupTargetTextForSlot(group, selIso, slot);
      const statusText = !mUid ? 'Boş sıra' : (isDone ? 'Okudu' : (isPast ? 'Okumadı' : 'Bekleniyor'));

      const badgeInner = isDone
        ? `<span style="width:20px;height:20px;display:inline-flex;">${ICONS.check}</span>`
        : (isMissed
            ? `<span style="width:18px;height:18px;display:inline-flex;">${ICONS.close}</span>`
            : String(slot));

      rosterHtml += `
        <div class="member-card ${isDone ? 'is-done' : (isMissed ? 'is-missed' : (!mUid ? 'is-empty' : ''))}">
          <div class="member-slot-badge">${badgeInner}</div>
          <div class="member-info">
            <div class="member-name">${escapeHtml(displayName)}</div>
            <div class="member-range">${escapeHtml(`Sıra ${slot} · ${slotRange} ${unit}`)}</div>
          </div>
          <span class="member-status-chip">${statusText}</span>
          ${mUid && totalSlots > 1 ? `
            <button class="drag-handle-btn" data-slot-cycle="${mUid}" aria-label="Sıra değiştir" title="Sırayı kaydır">${ICONS.dragHandle}</button>
          ` : ''}
        </div>
      `;
    }
    bodyHtml = `<div class="content-stack" style="padding-top:12px;">${rosterHtml}</div>`;
  }

  appRoot.innerHTML = `
    <header class="top-bar is-detail">
      <div class="top-bar-left">
        <button class="icon-btn-plain" id="detail-back-btn" aria-label="Listeye dön">${ICONS.back}</button>
        <div class="top-bar-title-group">
          <h1 class="app-title is-detail-group">${escapeHtml(groupDisplayTitle(group))}</h1>
        </div>
      </div>
      <div class="top-bar-actions">
        ${group.inviteCode ? `<button class="icon-btn-plain" id="group-share-btn" aria-label="Davet paylaş" title="Davet Bağlantısı">${ICONS.share}</button>` : ''}
        <button class="icon-btn-plain" id="group-edit-btn" aria-label="Grubu düzenle" title="Düzenle">${ICONS.edit}</button>
        <div class="card-menu-wrap">
          <button class="icon-btn-plain" id="group-more-btn" aria-label="Diğer seçenekler">${ICONS.moreVert}</button>
          <div class="card-menu-dropdown hidden" id="group-more-menu">
            <button class="card-menu-item is-danger" id="group-delete-btn">${ICONS.trash}<span>Gruptan Çık</span></button>
          </div>
        </div>
      </div>
    </header>

    <div class="assignment-strip">
      <div class="assignment-pill ${myDone ? 'is-done' : ''}">
        <span class="assignment-pill-range">${escapeHtml(minimalRange)}</span>
        <span class="assignment-pill-dot">·</span>
        <span class="assignment-pill-count ${doneUids.size > 0 && !myDone ? 'has-progress' : ''}">${doneUids.size}/${totalSlots}</span>
      </div>
      ${guide ? `
        <button class="assignment-guide-btn" id="open-guide-btn">
          ${ICONS.book}
          <span>${guide.kind === 'CEVSEN' ? 'Cevşen Oku' : "Kur'an Rehberi"}</span>
        </button>
      ` : ''}
    </div>

    ${renderCalendarCard((iso) => getGroupCompletedUids(group, iso).size / Math.max(1, totalSlots), { isGroup: true, startDateIso: group.startDateIso })}

    ${bodyHtml}

    <div class="bottom-action-bar">
      <div class="bottom-action-inner">
        <button class="okudum-cta-btn ${myDone ? 'is-done' : ''}" id="toggle-okudum-btn">
          ${myDone ? `<span style="width:20px;height:20px;display:inline-flex;">${ICONS.check}</span><span>Okudun</span>` : 'Okudum'}
        </button>
        ${(() => {
          const gStart = group.startDateIso || today;
          let earliest = null;
          for (let i = 90; i >= 1; i--) {
            const dIso = addDaysIso(today, -i);
            if (dIso < gStart) continue;
            if (!getGroupCompletedUids(group, dIso).has(uid)) { earliest = dIso; break; }
          }
          group._earliestMissedIso = earliest;
          return earliest ? `
            <button class="missed-clock-btn" id="jump-missed-btn" aria-label="İlk okunmayan güne git" title="İlk okunmayan güne git (${formatFriendlyDate(earliest)})">
              <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><polyline points="12 7 12 12 15.5 14"/></svg>
            </button>
          ` : '';
        })()}
      </div>
    </div>
  `;

  appRoot.querySelector('#detail-back-btn')?.addEventListener('click', openHome);
  wireCalendarEvents(group);

  appRoot.querySelector('#group-more-btn')?.addEventListener('click', (e) => {
    e.stopPropagation();
    appRoot.querySelector('#group-more-menu')?.classList.toggle('hidden');
  });
  appRoot.addEventListener('click', () => {
    appRoot.querySelector('#group-more-menu')?.classList.add('hidden');
  });

  appRoot.querySelector('#open-guide-btn')?.addEventListener('click', () => {
    if (!guide) return;
    readerCtrl.open({
      guide,
      isCompleted: myDone,
      isDarkApp: resolveIsDark(state.customization),
      onMarkCompleted: () => toggleGroupCompletion(group, selIso, true)
    });
  });

  appRoot.querySelector('#toggle-okudum-btn')?.addEventListener('click', (e) => {
    if (myDone) {
      toggleGroupCompletion(group, selIso, false);
    } else {
      launchOkudumFlight(e.currentTarget, selIso, {
        isGroup: true,
        onLanded: () => toggleGroupCompletion(group, selIso, true)
      });
    }
  });

  appRoot.querySelector('#jump-missed-btn')?.addEventListener('click', () => {
    const targetIso = group._earliestMissedIso;
    if (!targetIso) return;
    state.selectedDateIso = targetIso;
    state.calendarMonthCursor = parseIsoDate(targetIso);
    if (state.cloudUser) firebaseBridge.observeGroupDay(group.id, targetIso);
    renderApp();
  });

  const doShare = async () => {
    const shareUrl = `${window.location.origin}${window.location.pathname}?join=${group.inviteCode}`;
    const msg = `${groupDisplayTitle(group)} okuma grubumuza katıl!\n\n${shareUrl}\n\nDavet Kodu: ${group.inviteCode}`;
    if (navigator.share) {
      try { await navigator.share({ title: groupDisplayTitle(group), text: msg }); return; } catch (_) {}
    }
    try {
      await navigator.clipboard.writeText(msg);
      showToast(`Davet kodu kopyalandı: ${group.inviteCode}`);
    } catch (_) {
      showToast(`Davet Kodu: ${group.inviteCode}`);
    }
  };

  appRoot.querySelector('#group-share-btn')?.addEventListener('click', doShare);
  appRoot.querySelector('#single-share-invite-btn')?.addEventListener('click', doShare);
  appRoot.querySelector('#group-edit-btn')?.addEventListener('click', () => openGroupEditSheet(group));
  appRoot.querySelector('#group-delete-btn')?.addEventListener('click', async () => {
    if (!confirm(`"${groupDisplayTitle(group)}" grubundan ayrılmak istediğinize emin misiniz?`)) return;
    state.data.groups = state.data.groups.filter((x) => x.id !== group.id);
    persistLocal();
    if (state.cloudUser) await firebaseBridge.deleteGroup(group.id);
    showToast('Gruptan çıkıldı.');
    openHome();
  });

  appRoot.querySelectorAll('[data-slot-cycle]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const mUid = btn.getAttribute('data-slot-cycle');
      const curSlot = groupEffectiveSlotForUser(group, selIso, mUid);
      const delta = curSlot < totalSlots ? 1 : -(totalSlots - 1);
      swapGroupSlot(group, mUid, delta, selIso);
    });
  });
}

function renderPersonalDetail(tracker) {
  const selIso = state.selectedDateIso;
  const today = todayIso();
  const doneDates = getPersonalCompletedDates(tracker.id);
  const doneOnDate = doneDates.has(selIso);
  const guide = buildGuideForPersonal(tracker, doneDates.size);
  const detailTitle = formatTrackerDetailTitle(tracker.itemName);

  // Count completed days in currently displayed month
  const curYear = state.calendarMonthCursor.getFullYear();
  const curMonth = String(state.calendarMonthCursor.getMonth() + 1).padStart(2, '0');
  const monthPrefix = `${curYear}-${curMonth}-`;
  const monthlyCount = [...doneDates].filter((d) => d.startsWith(monthPrefix)).length;

  // Compute recent missed past days and earliest missed day (up to 90 days)
  const missedDays = [];
  const startIso = tracker.startDateIso || today;
  let earliestMissedIso = null;
  for (let i = 90; i >= 1; i--) {
    const dIso = addDaysIso(today, -i);
    if (dIso < startIso) continue;
    if (!doneDates.has(dIso)) {
      if (!earliestMissedIso) earliestMissedIso = dIso;
      if (i <= 14) missedDays.unshift(dIso);
    }
  }

  appRoot.innerHTML = `
    <header class="top-bar is-personal-detail">
      <button class="icon-btn-plain" id="detail-back-btn" aria-label="Listeye dön">${ICONS.back}</button>
      <h1 class="app-title is-detail-personal">${escapeHtml(detailTitle)}</h1>
      <div class="top-bar-actions">
        <button class="icon-btn-plain" id="personal-delete-btn" aria-label="Takibi sil">${ICONS.trash}</button>
      </div>
    </header>

    ${renderCalendarCard((iso) => (doneDates.has(iso) ? 1 : 0), { isGroup: false, startDateIso: startIso })}

    <section class="personal-centerpiece ${missedDays.length ? 'has-missed' : ''}">
      <div class="open-book-emblem" style="opacity:${doneOnDate ? '0.92' : '1'};">${ICONS.book}</div>

      ${doneOnDate ? `
        <p class="personal-done-msg">Bugün ${escapeHtml(String(tracker.targetAmount))} ${escapeHtml(tracker.itemName)} okudun</p>
      ` : `
        <div class="personal-target-row">
          <span class="personal-target-num">${escapeHtml(String(tracker.targetAmount))}</span>
          <span class="personal-target-name">${escapeHtml(tracker.itemName)}</span>
        </div>
      `}

      ${monthlyCount > 0 ? `<p class="personal-monthly-summary">Bu ay ${monthlyCount} gün okudun</p>` : ''}

      ${guide ? `
        <button class="personal-guide-pill" id="open-guide-btn">
          ${ICONS.book}
          <span>${guide.kind === 'CEVSEN' ? 'Cevşen Oku' : "Kur'an Rehberi"} · ${escapeHtml(guide.headline)}</span>
        </button>
      ` : ''}

      ${missedDays.length ? `
        <div class="content-stack" style="width:100%;padding:16px 0 0;">
          <div class="section-kicker">OKUNMAYAN GÜNLER</div>
          ${missedDays.map((dIso) => `
            <div class="member-card is-missed">
              <div class="member-info" style="text-align:left;">
                <div class="member-name">${formatFriendlyDate(dIso)}</div>
                <div class="member-range">${escapeHtml(String(tracker.targetAmount))} ${escapeHtml(tracker.itemName)}</div>
              </div>
              <button class="pill-btn pill-btn-primary" data-mark-missed="${dIso}" style="min-height:38px;padding:0 14px;font-size:12px;">Okudum</button>
            </div>
          `).join('')}
        </div>
      ` : ''}
    </section>

    <div class="bottom-action-bar">
      <div class="bottom-action-inner">
        <button class="okudum-cta-btn ${doneOnDate ? 'is-done' : ''}" id="toggle-okudum-btn">
          ${doneOnDate ? `<span style="width:20px;height:20px;display:inline-flex;">${ICONS.check}</span><span>Okudum</span>` : 'Okudum'}
        </button>
        ${earliestMissedIso ? `
          <button class="missed-clock-btn" id="jump-missed-btn" aria-label="İlk okunmayan güne git" title="İlk okunmayan güne git (${formatFriendlyDate(earliestMissedIso)})">
            <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><polyline points="12 7 12 12 15.5 14"/></svg>
          </button>
        ` : ''}
      </div>
    </div>
  `;

  appRoot.querySelector('#detail-back-btn')?.addEventListener('click', openHome);
  wireCalendarEvents(null);

  appRoot.querySelector('#open-guide-btn')?.addEventListener('click', () => {
    if (!guide) return;
    readerCtrl.open({
      guide,
      isCompleted: doneOnDate,
      isDarkApp: resolveIsDark(state.customization),
      onMarkCompleted: () => { if (!doneOnDate) togglePersonalCompletion(tracker, selIso); }
    });
  });

  appRoot.querySelector('#toggle-okudum-btn')?.addEventListener('click', (e) => {
    if (doneOnDate) {
      togglePersonalCompletion(tracker, selIso);
    } else {
      launchOkudumFlight(e.currentTarget, selIso, {
        isGroup: false,
        onLanded: () => togglePersonalCompletion(tracker, selIso)
      });
    }
  });

  appRoot.querySelector('#jump-missed-btn')?.addEventListener('click', () => {
    if (!earliestMissedIso) return;
    state.selectedDateIso = earliestMissedIso;
    state.calendarMonthCursor = parseIsoDate(earliestMissedIso);
    renderApp();
  });

  appRoot.querySelectorAll('[data-mark-missed]').forEach((btn) => {
    btn.addEventListener('click', () => {
      togglePersonalCompletion(tracker, btn.getAttribute('data-mark-missed'));
    });
  });

  appRoot.querySelector('#personal-delete-btn')?.addEventListener('click', async () => {
    if (!confirm(`"${tracker.itemName}" takibini silmek istediğinize emin misiniz?`)) return;
    state.data.personalTrackers = state.data.personalTrackers.filter((x) => x.id !== tracker.id);
    persistLocal();
    if (state.cloudUser) await firebaseBridge.deletePersonalTracker(tracker.id);
    showToast('Takip silindi.');
    openHome();
  });
}

// ==================== SHEETS (WIZARD, EDIT, SETTINGS) ====================
function closeSheet() {
  sheetRoot.classList.add('hidden');
  sheetRoot.innerHTML = '';
}

function openWizardSheet(initialMode = 'GROUP_TITLE') {
  let currentStep = initialMode === 'join' ? 'JOIN_INVITE_LINK' : 'GROUP_TITLE';
  const draft = {
    title: '',
    unitName: '',
    totalParts: '100',
    targetDays: '1',
    participants: '10',
    dailyQuota: '10',
    inviteLink: ''
  };

  const stepMeta = () => {
    switch (currentStep) {
      case 'GROUP_TITLE': return [1, 5];
      case 'UNIT_NAME': return [2, 5];
      case 'TOTAL_PARTS': return [3, 5];
      case 'CHOOSE_MODE': return [4, 5];
      case 'FLEXIBLE_DAYS': return [5, 5];
      case 'FIXED_PARTICIPANTS': return [5, 6];
      case 'FIXED_DAILY_QUOTA': return [6, 6];
      case 'JOIN_INVITE_LINK': return [2, 2];
      default: return [1, 5];
    }
  };

  const handleBack = () => {
    switch (currentStep) {
      case 'GROUP_TITLE': return closeSheet();
      case 'UNIT_NAME': currentStep = 'GROUP_TITLE'; break;
      case 'TOTAL_PARTS': currentStep = 'UNIT_NAME'; break;
      case 'CHOOSE_MODE': currentStep = 'TOTAL_PARTS'; break;
      case 'FLEXIBLE_DAYS': currentStep = 'CHOOSE_MODE'; break;
      case 'FIXED_PARTICIPANTS': currentStep = 'CHOOSE_MODE'; break;
      case 'FIXED_DAILY_QUOTA': currentStep = 'FIXED_PARTICIPANTS'; break;
      case 'JOIN_INVITE_LINK': currentStep = 'GROUP_TITLE'; break;
    }
    draw();
  };

  const draw = () => {
    sheetRoot.classList.remove('hidden');
    sheetRoot.onclick = null;
    const [stepNum, totalSteps] = stepMeta();
    const dotsHtml = Array.from({ length: totalSteps }, (_, idx) => {
      const cls = idx === stepNum - 1 ? 'is-active' : (idx < stepNum - 1 ? 'is-done' : '');
      return `<span class="wizard-dot ${cls}"></span>`;
    }).join('');

    let bodyHtml = '';

    if (currentStep === 'GROUP_TITLE') {
      const canNext = draft.title.trim().length > 0;
      bodyHtml = `
        <h2 class="wizard-question">Grubun başlığı ne olsun?</h2>
        <div class="wizard-chip-row">
          ${GROUP_PRESETS.map((p) => `
            <button class="wizard-chip ${draft.title.trim().toLowerCase() === p.title.toLowerCase() ? 'is-selected' : ''}" data-preset-id="${p.id}">${escapeHtml(p.title)}</button>
          `).join('')}
        </div>
        <input class="wizard-pill-input" id="wiz-input" maxlength="40" placeholder="Cevşen" value="${escapeHtml(draft.title)}" />
        <button class="wizard-next-btn" id="wiz-next-btn" ${canNext ? '' : 'disabled'}>İleri</button>
        <button class="wizard-join-pill" id="wiz-open-join">${ICONS.link}<span>Davet Bağlantısıyla Katıl</span></button>
      `;
    } else if (currentStep === 'UNIT_NAME') {
      const canNext = draft.unitName.trim().length > 0;
      bodyHtml = `
        <h2 class="wizard-question">Okunacak parçanın ismi nedir?</h2>
        <div class="wizard-chip-row">
          ${['Bâb', 'Cüz', 'Sayfa', 'Hizb', 'Bölüm'].map((u) => `
            <button class="wizard-chip ${draft.unitName.trim().toLowerCase() === u.toLowerCase() ? 'is-selected' : ''}" data-unit-chip="${u}">${u}</button>
          `).join('')}
        </div>
        <input class="wizard-pill-input" id="wiz-input" maxlength="32" placeholder="Bâb" value="${escapeHtml(draft.unitName)}" />
        <button class="wizard-next-btn" id="wiz-next-btn" ${canNext ? '' : 'disabled'}>İleri</button>
      `;
    } else if (currentStep === 'TOTAL_PARTS') {
      const n = parseInt(draft.totalParts, 10);
      const canNext = Number.isFinite(n) && n >= 1 && n <= 100000;
      bodyHtml = `
        <h2 class="wizard-question">Okunacak şey toplam kaç parça?</h2>
        <input class="wizard-pill-input" id="wiz-input" type="number" min="1" max="100000" placeholder="100" value="${escapeHtml(draft.totalParts)}" />
        ${draft.unitName.trim() ? `<span class="wizard-helper-note">${escapeHtml(draft.unitName.trim())}</span>` : ''}
        <button class="wizard-next-btn" id="wiz-next-btn" ${canNext ? '' : 'disabled'}>İleri</button>
      `;
    } else if (currentStep === 'CHOOSE_MODE') {
      bodyHtml = `
        <h2 class="wizard-question">Dağıtım nasıl olsun?</h2>
        <button class="wizard-mode-card is-highlighted" id="wiz-mode-flex">
          <span style="width:24px;height:24px;display:inline-flex;flex-shrink:0;margin-top:2px;">${ICONS.sparkles}</span>
          <div>
            <div style="font-size:16px;font-weight:700;margin-bottom:3px;">Esnek Mod</div>
            <div style="font-size:13px;opacity:0.76;line-height:1.4;">Bitiş süresini seç; gruptaki kişi sayısına göre parça otomatik eşit bölünsün</div>
          </div>
        </button>
        <button class="wizard-mode-card" id="wiz-mode-fixed">
          <span style="width:24px;height:24px;display:inline-flex;flex-shrink:0;margin-top:2px;">${ICONS.tune}</span>
          <div>
            <div style="font-size:16px;font-weight:700;margin-bottom:3px;">Sabit Mod</div>
            <div style="font-size:13px;opacity:0.76;line-height:1.4;">Kişi sayısı ve günlük parça sayısını kendin belirle</div>
          </div>
        </button>
      `;
    } else if (currentStep === 'FLEXIBLE_DAYS') {
      const total = parseInt(draft.totalParts, 10) || 0;
      const days = parseInt(draft.targetDays, 10) || 0;
      const canSubmit = total >= 1 && days >= 1 && days <= 3650 && draft.title.trim().length > 0;
      const unit = draft.unitName.trim() ? ` ${draft.unitName.trim()}` : '';
      const per10 = total > 0 && days > 0 ? Math.max(1, Math.ceil(total / (days * 10))) : 0;
      const per12 = total > 0 && days > 0 ? Math.max(1, Math.ceil(total / (days * 12))) : 0;
      bodyHtml = `
        <h2 class="wizard-question">Toplam kaç günde bitsin?</h2>
        <input class="wizard-pill-input" id="wiz-input" type="number" min="1" max="3650" placeholder="1" value="${escapeHtml(draft.targetDays)}" />
        <span class="wizard-helper-note">gün</span>
        ${canSubmit ? `<div class="wizard-preview-badge">10 kişi: 1–${per10}${escapeHtml(unit)} · 12 kişi: 1–${per12}${escapeHtml(unit)}</div>` : ''}
        <p class="wizard-helper-note">1 kişi varken otomatik Esnek Mod açılır; davet bağlantısıyla başkaları katıldıkça parçalar yeniden eşit bölünür.</p>
        <button class="wizard-next-btn" id="wiz-submit-flex" ${canSubmit ? '' : 'disabled'}>Grup Oluştur</button>
      `;
    } else if (currentStep === 'FIXED_PARTICIPANTS') {
      const count = parseInt(draft.participants, 10);
      const canNext = Number.isFinite(count) && count >= 1 && count <= 500;
      bodyHtml = `
        <h2 class="wizard-question">Kaç kişi okuyacak?</h2>
        <input class="wizard-pill-input" id="wiz-input" type="number" min="1" max="500" placeholder="10" value="${escapeHtml(draft.participants)}" />
        <p class="wizard-helper-note">1 kişi varken otomatik Esnek Mod açılır; davet bağlantısıyla başkaları katıldıkça parçalar yeniden eşit bölünür.</p>
        <button class="wizard-next-btn" id="wiz-next-btn" ${canNext ? '' : 'disabled'}>İleri</button>
      `;
    } else if (currentStep === 'FIXED_DAILY_QUOTA') {
      const total = parseInt(draft.totalParts, 10) || 0;
      const count = parseInt(draft.participants, 10) || 0;
      const quota = parseInt(draft.dailyQuota, 10) || 0;
      const canSubmit = total >= 1 && count >= 1 && quota >= 1 && draft.title.trim().length > 0;
      const unit = draft.unitName.trim() ? ` ${draft.unitName.trim()}` : '';
      const d1End = Math.min(total, quota);
      const d2Start = (quota % total) + 1;
      const d2End = Math.min(total, d2Start + quota - 1);
      bodyHtml = `
        <h2 class="wizard-question">Kişi başı günde kaç parça?</h2>
        <input class="wizard-pill-input" id="wiz-input" type="number" min="1" max="100000" placeholder="10" value="${escapeHtml(draft.dailyQuota)}" />
        ${draft.unitName.trim() ? `<span class="wizard-helper-note">${escapeHtml(draft.unitName.trim())}</span>` : ''}
        ${canSubmit ? `<div class="wizard-preview-badge">Gün 1: 1–${d1End}${escapeHtml(unit)} · Gün 2: ${d2Start}–${d2End}${escapeHtml(unit)}</div>` : ''}
        <p class="wizard-helper-note">Sıralamayı grup içinden kişiyi basılı tutup kaydırarak değiştirebilirsiniz.</p>
        <button class="wizard-next-btn" id="wiz-submit-fixed" ${canSubmit ? '' : 'disabled'}>Grup Oluştur</button>
      `;
    } else if (currentStep === 'JOIN_INVITE_LINK') {
      const canJoin = Boolean(extractInviteCode(draft.inviteLink));
      bodyHtml = `
        <h2 class="wizard-question">Davet bağlantısını yapıştırın</h2>
        <input class="wizard-pill-input" id="wiz-input" placeholder="okudum://join/K7M4P2" value="${escapeHtml(draft.inviteLink)}" />
        <p class="wizard-helper-note">Arkadaşınızın paylaştığı bağlantıyı doğrudan açabilir veya davet kodunu buraya yapıştırabilirsiniz.</p>
        <button class="wizard-next-btn" id="wiz-join-submit" ${canJoin ? '' : 'disabled'}>Gruba Katıl</button>
      `;
    }

    sheetRoot.innerHTML = `
      <div class="wizard-screen">
        <div class="wizard-topbar">
          <button class="icon-btn-plain" id="wiz-back-btn" aria-label="Geri">${ICONS.back}</button>
          <div class="wizard-dots">${dotsHtml}</div>
          <button class="wizard-cancel-btn" id="wiz-cancel-btn">Vazgeç</button>
        </div>
        <div class="wizard-body">
          <div class="wizard-step-label">Adım ${stepNum} / ${totalSteps}</div>
          ${bodyHtml}
        </div>
      </div>
    `;

    sheetRoot.querySelector('#wiz-back-btn')?.addEventListener('click', handleBack);
    sheetRoot.querySelector('#wiz-cancel-btn')?.addEventListener('click', closeSheet);

    const inputEl = sheetRoot.querySelector('#wiz-input');
    const nextBtn = sheetRoot.querySelector('#wiz-next-btn');

    if (currentStep === 'GROUP_TITLE') {
      inputEl?.addEventListener('input', (e) => {
        draft.title = e.target.value;
        if (nextBtn) nextBtn.disabled = !draft.title.trim();
      });
      sheetRoot.querySelectorAll('[data-preset-id]').forEach((b) => {
        b.addEventListener('click', () => {
          const p = GROUP_PRESETS.find((x) => x.id === b.getAttribute('data-preset-id'));
          if (!p) return;
          draft.title = p.title;
          draft.unitName = p.unitName;
          draft.totalParts = String(p.totalParts);
          draft.participants = String(p.participantCount);
          draft.dailyQuota = String(p.dailyQuota);
          draft.targetDays = String(p.targetDays || 1);
          draw();
        });
      });
      nextBtn?.addEventListener('click', () => {
        if (!draft.title.trim()) return;
        currentStep = 'UNIT_NAME';
        draw();
      });
      sheetRoot.querySelector('#wiz-open-join')?.addEventListener('click', () => {
        currentStep = 'JOIN_INVITE_LINK';
        draw();
      });
    } else if (currentStep === 'UNIT_NAME') {
      inputEl?.addEventListener('input', (e) => {
        draft.unitName = e.target.value;
        if (nextBtn) nextBtn.disabled = !draft.unitName.trim();
      });
      sheetRoot.querySelectorAll('[data-unit-chip]').forEach((b) => {
        b.addEventListener('click', () => {
          draft.unitName = b.getAttribute('data-unit-chip');
          draw();
        });
      });
      nextBtn?.addEventListener('click', () => {
        if (!draft.unitName.trim()) return;
        currentStep = 'TOTAL_PARTS';
        draw();
      });
    } else if (currentStep === 'TOTAL_PARTS') {
      inputEl?.addEventListener('input', (e) => {
        draft.totalParts = e.target.value;
        const n = parseInt(draft.totalParts, 10);
        if (nextBtn) nextBtn.disabled = !(Number.isFinite(n) && n >= 1 && n <= 100000);
      });
      nextBtn?.addEventListener('click', () => {
        currentStep = 'CHOOSE_MODE';
        draw();
      });
    } else if (currentStep === 'CHOOSE_MODE') {
      sheetRoot.querySelector('#wiz-mode-flex')?.addEventListener('click', () => {
        currentStep = 'FLEXIBLE_DAYS';
        draw();
      });
      sheetRoot.querySelector('#wiz-mode-fixed')?.addEventListener('click', () => {
        currentStep = 'FIXED_PARTICIPANTS';
        draw();
      });
    } else if (currentStep === 'FLEXIBLE_DAYS') {
      inputEl?.addEventListener('input', (e) => {
        draft.targetDays = e.target.value;
        draw();
      });
      sheetRoot.querySelector('#wiz-submit-flex')?.addEventListener('click', () => {
        const totalParts = Math.max(1, parseInt(draft.totalParts, 10) || 100);
        const targetDays = Math.max(1, parseInt(draft.targetDays, 10) || 1);
        const dailyQuota = Math.max(1, Math.ceil(totalParts / targetDays));
        closeSheet();
        createGroupTracker({
          title: draft.title.trim(),
          unitName: draft.unitName.trim() || 'Parça',
          totalParts,
          participantCount: 1,
          dailyQuota,
          isFlexibleMode: true,
          targetDays
        });
      });
    } else if (currentStep === 'FIXED_PARTICIPANTS') {
      inputEl?.addEventListener('input', (e) => {
        draft.participants = e.target.value;
        const n = parseInt(draft.participants, 10);
        if (nextBtn) nextBtn.disabled = !(Number.isFinite(n) && n >= 1 && n <= 500);
      });
      nextBtn?.addEventListener('click', () => {
        const count = parseInt(draft.participants, 10) || 1;
        if (count === 1) {
          currentStep = 'FLEXIBLE_DAYS';
        } else {
          const total = Math.max(1, parseInt(draft.totalParts, 10) || 100);
          const curQ = parseInt(draft.dailyQuota, 10);
          if (!curQ || curQ < 1 || curQ > total) {
            draft.dailyQuota = String(Math.max(1, Math.floor(total / count)));
          }
          currentStep = 'FIXED_DAILY_QUOTA';
        }
        draw();
      });
    } else if (currentStep === 'FIXED_DAILY_QUOTA') {
      inputEl?.addEventListener('input', (e) => {
        draft.dailyQuota = e.target.value;
        draw();
      });
      sheetRoot.querySelector('#wiz-submit-fixed')?.addEventListener('click', () => {
        const totalParts = Math.max(1, parseInt(draft.totalParts, 10) || 100);
        const participantCount = Math.max(1, parseInt(draft.participants, 10) || 1);
        const dailyQuota = Math.max(1, parseInt(draft.dailyQuota, 10) || 1);
        closeSheet();
        createGroupTracker({
          title: draft.title.trim(),
          unitName: draft.unitName.trim() || 'Parça',
          totalParts,
          participantCount,
          dailyQuota,
          isFlexibleMode: participantCount <= 1,
          targetDays: 1
        });
      });
    } else if (currentStep === 'JOIN_INVITE_LINK') {
      const joinBtn = sheetRoot.querySelector('#wiz-join-submit');
      inputEl?.addEventListener('input', (e) => {
        draft.inviteLink = e.target.value;
        if (joinBtn) joinBtn.disabled = !extractInviteCode(draft.inviteLink);
      });
      joinBtn?.addEventListener('click', async () => {
        const code = extractInviteCode(draft.inviteLink);
        if (!code) return showToast('Geçerli bir davet kodu girin.');
        try {
          const gid = await firebaseBridge.joinGroupByCode(code);
          closeSheet();
          showToast('Gruba katıldınız!');
          openDetail('group', gid);
        } catch (err) {
          showToast(err.message || 'Gruba katılınamadı.');
        }
      });
    }
  };
  draw();
}

function openGroupEditSheet(group) {
  sheetRoot.classList.remove('hidden');
  sheetRoot.innerHTML = `
    <div class="sheet-panel">
      <div class="sheet-handle"></div>
      <div class="sheet-header">
        <h2>Grubu Düzenle</h2>
        <button class="icon-btn" id="sheet-x">✕</button>
      </div>
      <div class="field-group">
        <label class="field-label">Grup Başlığı</label>
        <input class="text-input" id="ed-title" value="${escapeHtml(groupDisplayTitle(group))}" />
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
        <div class="field-group">
          <label class="field-label">Parça İsmi</label>
          <input class="text-input" id="ed-unit" value="${escapeHtml(groupDisplayUnit(group))}" />
        </div>
        <div class="field-group">
          <label class="field-label">Toplam Parça</label>
          <input class="text-input" id="ed-total" type="number" min="1" value="${group.totalParts}" />
        </div>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
        <div class="field-group">
          <label class="field-label">Kişi Sayısı</label>
          <input class="text-input" id="ed-count" type="number" min="1" value="${group.participantCount}" />
        </div>
        <div class="field-group">
          <label class="field-label">Günlük Parça</label>
          <input class="text-input" id="ed-quota" type="number" min="1" value="${group.dailyQuota}" />
        </div>
      </div>
      <button class="pill-btn pill-btn-primary" id="ed-save">Kaydet</button>
    </div>
  `;
  sheetRoot.onclick = (e) => { if (e.target === sheetRoot) closeSheet(); };
  sheetRoot.querySelector('#sheet-x')?.addEventListener('click', closeSheet);
  sheetRoot.querySelector('#ed-save')?.addEventListener('click', async () => {
    group.title = sheetRoot.querySelector('#ed-title').value.trim() || group.title;
    group.unitName = sheetRoot.querySelector('#ed-unit').value.trim() || group.unitName;
    group.totalParts = Math.max(1, Number(sheetRoot.querySelector('#ed-total').value) || group.totalParts);
    group.participantCount = Math.max(1, Number(sheetRoot.querySelector('#ed-count').value) || group.participantCount);
    group.dailyQuota = Math.max(1, Number(sheetRoot.querySelector('#ed-quota').value) || group.dailyQuota);
    persistLocal();
    if (state.cloudUser) await firebaseBridge.saveGroup(group);
    closeSheet();
    showToast('Grup güncellendi.');
    renderApp();
  });
}

function openSettingsSheet() {
  const draw = () => {
    const cfg = state.customization;
    const fbCfg = loadFirebaseConfig();
    const isDark = document.body.classList.contains('theme-dark');
    const gradPreview = isDark
      ? 'linear-gradient(135deg, #000004, #15206E, #000003)'
      : 'linear-gradient(135deg, #FFF6F5, #FFA6A3, #FFF7F6)';

    sheetRoot.classList.remove('hidden');
    sheetRoot.innerHTML = `
      <div class="sheet-panel">
        <div class="sheet-handle"></div>
        <h2 style="margin:4px 0 20px;font-size:22px;font-weight:800;">Ayarlar</h2>

        <div class="field-label" style="margin-bottom:12px;">GÖRÜNÜM</div>

        <div style="font-size:14px;font-weight:700;margin-bottom:10px;">Tema Modu</div>
        <div class="settings-seg-track">
          <button class="settings-seg-btn ${cfg.themeMode === 'SYSTEM' ? 'is-active' : ''}" data-theme-mode="SYSTEM">Sistem</button>
          <button class="settings-seg-btn ${cfg.themeMode === 'LIGHT' ? 'is-active' : ''}" data-theme-mode="LIGHT">Açık</button>
          <button class="settings-seg-btn ${cfg.themeMode === 'DARK' ? 'is-active' : ''}" data-theme-mode="DARK">Koyu</button>
        </div>

        <div class="grad-pill-row" id="set-grad-toggle" role="switch" aria-checked="${cfg.gradientEnabled}" style="margin-top:16px;">
          <span class="grad-preview-dot" style="background:${gradPreview};"></span>
          <div style="flex:1;min-width:0;">
            <div style="font-size:15px;font-weight:700;color:var(--on-card-primary, var(--primary-text));">Gradyen Arkaplan</div>
            <div style="font-size:12px;color:var(--on-card-muted, var(--muted-text));">${cfg.gradientEnabled ? 'Açık · Yumuşak renk geçişi' : 'Kapalı · Düz arkaplan'}</div>
          </div>
          <div class="switch-track ${cfg.gradientEnabled ? 'is-on' : ''}"><div class="switch-thumb"></div></div>
        </div>

        <div class="settings-divider"></div>

        <div class="field-label" style="margin-bottom:10px;">HESAP</div>
        ${state.cloudUser ? `
          <div class="account-name-pill">
            <span>${escapeHtml(state.cloudUser.displayName || state.cloudUser.email || 'Okuyucu')}</span>
          </div>
          <button class="account-signout-link" id="fb-signout-btn">Çıkış Yap</button>
        ` : `
          <div style="font-size:16px;font-weight:700;margin-bottom:4px;">Misafir Modu</div>
          <div style="font-size:12.5px;line-height:1.45;color:var(--muted-text);margin-bottom:14px;">
            Google hesabınızla giriş yaparak tüm okumalarınızı ve gruplarınızı bulutta güvenle eşitleyebilirsiniz.
          </div>
          ${fbCfg ? `<button class="pill-btn pill-btn-primary" id="fb-signin-btn">Google ile Giriş Yap</button>` : ''}
          ${state.lastAuthError ? `<div style="margin-top:10px;padding:10px 12px;border-radius:14px;background:var(--missed-box);color:var(--missed-text);font-size:12px;line-height:1.4;font-weight:600;">${escapeHtml(state.lastAuthError)}</div>` : ''}
        `}
      </div>
    `;

    sheetRoot.onclick = (e) => { if (e.target === sheetRoot) closeSheet(); };
    sheetRoot.querySelectorAll('[data-theme-mode]').forEach((b) => {
      b.addEventListener('click', () => {
        state.customization.themeMode = b.getAttribute('data-theme-mode');
        saveCustomization(state.customization);
        applyCustomizationToDom(state.customization);
        draw();
      });
    });
    sheetRoot.querySelector('#set-grad-toggle')?.addEventListener('click', () => {
      state.customization.gradientEnabled = !state.customization.gradientEnabled;
      saveCustomization(state.customization);
      applyCustomizationToDom(state.customization);
      draw();
    });
    sheetRoot.querySelector('#fb-signin-btn')?.addEventListener('click', async (e) => {
      const btn = e.currentTarget;
      state.lastAuthError = null;
      btn.disabled = true;
      btn.textContent = 'Giriş yapılıyor...';
      try {
        const mode = await firebaseBridge.signInWithGoogle();
        if (mode !== 'redirect') {
          if (state.cloudUser) closeSheet();
          else draw();
        }
      } catch (err) {
        state.lastAuthError = err?.message || 'Giriş yapılamadı.';
        showToast(state.lastAuthError);
        draw();
      }
    });
    sheetRoot.querySelector('#fb-signout-btn')?.addEventListener('click', async () => {
      state.lastAuthError = null;
      closeSheet();
      await firebaseBridge.signOut();
    });
  };
  draw();
}

// ==================== BOOT ====================
applyCustomizationToDom(state.customization);
renderApp();

// Initialize Firebase Web Sync if configured
firebaseBridge.init();

// Handle shared ?join=CODE invite link automatically
const urlJoinCode = extractInviteCode(window.location.search || window.location.hash);
if (urlJoinCode) {
  openWizardSheet('join');
  setTimeout(() => {
    const inp = sheetRoot.querySelector('#wiz-join-input');
    if (inp) inp.value = urlJoinCode;
  }, 60);
}

// Register PWA Service Worker
if ('serviceWorker' in navigator && (location.protocol === 'https:' || location.hostname === 'localhost')) {
  navigator.serviceWorker.register('./sw.js').catch(() => {});
}
