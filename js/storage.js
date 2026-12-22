/**
 * Okudum Web — LocalStorage persistence + optional live Firebase Auth & Firestore sync
 * matching the exact Android OkudumRepository.kt collection schema.
 */
import { createDefaultCustomization, generateInviteCode, todayIso } from './presets.js';

const STORAGE_KEYS = {
  STATE: 'okudum_web_state_v1',
  CUSTOMIZATION: 'okudum_web_custom_v1',
  CEVSEN_READER: 'okudum_web_cevsen_reader_v1',
  FIREBASE_CFG: 'okudum_web_firebase_cfg_v1'
};

export function createGuestUserId() {
  try {
    const saved = localStorage.getItem('okudum_guest_uid');
    if (saved) return saved;
    const fresh = 'guest_' + Math.random().toString(36).slice(2, 10);
    localStorage.setItem('okudum_guest_uid', fresh);
    return fresh;
  } catch (_) {
    return 'guest_' + Math.random().toString(36).slice(2, 10);
  }
}

export function loadLocalState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEYS.STATE);
    if (raw) {
      const parsed = JSON.parse(raw);
      return {
        displayName: parsed.displayName || 'Okuyucu',
        personalTrackers: Array.isArray(parsed.personalTrackers) ? parsed.personalTrackers : [],
        personalCompletions: Array.isArray(parsed.personalCompletions) ? parsed.personalCompletions : [],
        groups: Array.isArray(parsed.groups) ? parsed.groups : [],
        groupDays: parsed.groupDays && typeof parsed.groupDays === 'object' ? parsed.groupDays : {},
        orderIds: Array.isArray(parsed.orderIds) ? parsed.orderIds : []
      };
    }
  } catch (_) {
    // fallback to clean initial state
  }
  return {
    displayName: 'Okuyucu',
    personalTrackers: [],
    personalCompletions: [],
    groups: [],
    groupDays: {},
    orderIds: []
  };
}

export function saveLocalState(state) {
  try {
    localStorage.setItem(STORAGE_KEYS.STATE, JSON.stringify(state));
  } catch (_) {
    // ignore storage quota errors
  }
}

export function loadCustomization() {
  const def = createDefaultCustomization();
  try {
    const raw = localStorage.getItem(STORAGE_KEYS.CUSTOMIZATION);
    if (!raw) return def;
    const parsed = JSON.parse(raw);
    return {
      ...def,
      ...parsed,
      light: {
        ...def.light,
        ...(parsed.light || {}),
        boxes: { ...def.light.boxes, ...(parsed.light?.boxes || {}) }
      },
      dark: {
        ...def.dark,
        ...(parsed.dark || {}),
        boxes: { ...def.dark.boxes, ...(parsed.dark?.boxes || {}) }
      }
    };
  } catch (_) {
    return def;
  }
}

export function saveCustomization(cfg) {
  try {
    localStorage.setItem(STORAGE_KEYS.CUSTOMIZATION, JSON.stringify(cfg));
  } catch (_) {}
}

export function loadCevsenSettings(isDarkApp) {
  const defaults = {
    backgroundStyle: isDarkApp ? 'SOLID_PURE_BLACK' : 'SOLID_WHITE',
    customBgColor: isDarkApp ? '#000000' : '#FFFFFF',
    fontScale: 1.20,
    showArabic: true,
    showTranslit: false,
    showMeaning: false
  };
  try {
    const raw = localStorage.getItem(STORAGE_KEYS.CEVSEN_READER);
    if (!raw) return defaults;
    const parsed = JSON.parse(raw);
    const merged = { ...defaults, ...parsed };
    if (!merged.showArabic && !merged.showTranslit && !merged.showMeaning) {
      merged.showArabic = true;
    }
    return merged;
  } catch (_) {
    return defaults;
  }
}

export function saveCevsenSettings(settings) {
  try {
    localStorage.setItem(STORAGE_KEYS.CEVSEN_READER, JSON.stringify(settings));
  } catch (_) {}
}

export function loadFirebaseConfig() {
  if (window.OKUDUM_FIREBASE_CONFIG && window.OKUDUM_FIREBASE_CONFIG.apiKey) {
    return window.OKUDUM_FIREBASE_CONFIG;
  }
  try {
    const raw = localStorage.getItem(STORAGE_KEYS.FIREBASE_CFG);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (parsed && parsed.apiKey && parsed.projectId) return parsed;
    }
  } catch (_) {}
  return null;
}

export function saveFirebaseConfig(cfg) {
  if (!cfg) {
    localStorage.removeItem(STORAGE_KEYS.FIREBASE_CFG);
    return;
  }
  localStorage.setItem(STORAGE_KEYS.FIREBASE_CFG, JSON.stringify(cfg));
}

/**
 * Optional real-time Firebase Web Sync Bridge (uses exact Android Firestore collections).
 */
export class FirebaseSyncBridge {
  constructor(onSyncUpdate, onAuthChanged, onError) {
    this.onSyncUpdate = onSyncUpdate;
    this.onAuthChanged = onAuthChanged;
    this.onError = onError;
    this.app = null;
    this.auth = null;
    this.db = null;
    this.user = null;
    this.unsubs = [];
    this.dayUnsubs = new Map();
    this.mods = null;
    this.enabled = false;
  }

  async init() {
    const cfg = loadFirebaseConfig();
    if (!cfg) return false;
    try {
      const [appMod, authMod, fsMod] = await Promise.all([
        import('https://www.gstatic.com/firebasejs/10.12.5/firebase-app.js'),
        import('https://www.gstatic.com/firebasejs/10.12.5/firebase-auth.js'),
        import('https://www.gstatic.com/firebasejs/10.12.5/firebase-firestore.js')
      ]);
      this.mods = { appMod, authMod, fsMod };
      const existing = appMod.getApps().find((a) => a.name === 'okudum-web');
      this.app = existing || appMod.initializeApp(cfg, 'okudum-web');
      this.auth = authMod.getAuth(this.app);
      try {
        await authMod.setPersistence(this.auth, authMod.browserLocalPersistence);
      } catch (_) {}

      const dbId = cfg.databaseId && cfg.databaseId !== '(default)' ? cfg.databaseId : undefined;
      this.db = dbId ? fsMod.getFirestore(this.app, dbId) : fsMod.getFirestore(this.app);
      this.enabled = true;

      authMod.onAuthStateChanged(this.auth, (user) => {
        this._applyAuthUser(user);
      });

      authMod.getRedirectResult(this.auth).then((res) => {
        if (res?.user) {
          this._applyAuthUser(res.user);
        }
      }).catch((err) => {
        console.warn('Firebase redirect result error:', err);
        this.onError?.(err);
      });

      return true;
    } catch (err) {
      console.warn('Firebase Web init skipped:', err);
      this.onError?.(err);
      return false;
    }
  }

  _applyAuthUser(user) {
    const prevUid = this.user?.uid || null;
    const nextUid = user?.uid || null;
    this.user = user || null;
    if (prevUid !== nextUid) {
      this.clearListeners();
      if (user) {
        this.startListeners(user.uid);
      }
      this.onAuthChanged(user || null);
    }
  }

  clearListeners() {
    this.unsubs.forEach((u) => { try { u(); } catch (_) {} });
    this.unsubs = [];
    this.dayUnsubs.forEach((u) => { try { u(); } catch (_) {} });
    this.dayUnsubs.clear();
  }

  async signInWithGoogle({ useRedirect = false } = {}) {
    if (!this.enabled) {
      const ok = await this.init();
      if (!ok) throw new Error('Önce Firebase Web yapılandırmasını kaydedin.');
    }
    const provider = new this.mods.authMod.GoogleAuthProvider();
    provider.setCustomParameters({ prompt: 'select_account' });

    const ua = navigator.userAgent || '';
    const isIOS = /iPad|iPhone|iPod/.test(ua) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
    const isMobile = isIOS || /Android|Mobile|SamsungBrowser/i.test(ua);
    const isStandalone = window.matchMedia?.('(display-mode: standalone)').matches || window.navigator.standalone === true;
    const isSameOriginAuth = loadFirebaseConfig()?.authDomain === window.location.host;
    // When /__/auth proxy is same-origin (Vercel), signInWithRedirect is 100% first-party and works on iOS Safari, iOS Chrome, and Samsung Internet.
    const preferRedirect = useRedirect
      || (isSameOriginAuth && (isMobile || isStandalone))
      || (!isIOS && (isStandalone || /SamsungBrowser/i.test(ua)));

    if (preferRedirect) {
      await this.mods.authMod.signInWithRedirect(this.auth, provider);
      return 'redirect';
    }

    try {
      const cred = await this.mods.authMod.signInWithPopup(this.auth, provider);
      if (cred?.user) {
        this._applyAuthUser(cred.user);
      }
      return 'popup';
    } catch (err) {
      const code = err?.code || '';
      if (code === 'auth/unauthorized-domain') {
        throw new Error(`Bu site adresi (${window.location.hostname}) Firebase Yetkili Alan Adları listesinde ekli değil.`);
      }
      if (code === 'auth/popup-blocked') {
        if (isIOS) {
          throw new Error("Açılır pencere engellendi. iPhone'da Ayarlar → Safari → Açılır Pencereleri Engelle seçeneğini kapatıp tekrar deneyin.");
        }
        await this.mods.authMod.signInWithRedirect(this.auth, provider);
        return 'redirect';
      }
      if (
        !isIOS &&
        (code === 'auth/cancelled-popup-request' || code === 'auth/operation-not-supported-in-this-environment')
      ) {
        await this.mods.authMod.signInWithRedirect(this.auth, provider);
        return 'redirect';
      }
      throw new Error(code ? `Giriş hatası (${code}): ${err.message || ''}` : (err?.message || 'Giriş yapılamadı.'));
    }
  }

  async signOut() {
    if (this.auth) {
      await this.mods.authMod.signOut(this.auth);
    }
  }

  startListeners(uid) {
    const { collection, query, where, onSnapshot } = this.mods.fsMod;
    const onErr = (err) => {
      console.warn('Firestore sync error:', err);
      this.onError?.(err);
    };

    this.unsubs.push(
      onSnapshot(collection(this.db, 'users', uid, 'personalTrackers'), (snap) => {
        const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        this.onSyncUpdate({ type: 'personalTrackers', data: list });
      }, onErr)
    );

    this.unsubs.push(
      onSnapshot(collection(this.db, 'users', uid, 'personalCompletions'), (snap) => {
        const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        this.onSyncUpdate({ type: 'personalCompletions', data: list });
      }, onErr)
    );

    const gQuery = query(collection(this.db, 'groupTrackers'), where('memberUids', 'array-contains', uid));
    this.unsubs.push(
      onSnapshot(gQuery, (snap) => {
        const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        this.onSyncUpdate({ type: 'groups', data: list });
      }, onErr)
    );
  }

  observeGroupDay(groupId, dateIso) {
    if (!this.enabled || !this.user || !groupId) return;
    // Observe the entire group's days subcollection once so all past/present calendar days stay live-synced
    const allKey = `all_${groupId}`;
    if (!this.dayUnsubs.has(allKey)) {
      const { collection, onSnapshot } = this.mods.fsMod;
      const unsub = onSnapshot(
        collection(this.db, 'groupTrackers', groupId, 'days'),
        (snap) => {
          snap.docChanges().forEach((chg) => {
            const dIso = chg.doc.id;
            const data = chg.type === 'removed'
              ? { dateIso: dIso, completedUids: [], completedNames: {} }
              : chg.doc.data();
            this.onSyncUpdate({ type: 'groupDay', groupId, dateIso: dIso, data });
          });
        },
        (err) => console.warn('Group days listener error:', err)
      );
      this.dayUnsubs.set(allKey, unsub);
    }
  }

  async savePersonalTracker(tracker) {
    if (!this.user) return;
    const { doc, setDoc, getDoc, serverTimestamp } = this.mods.fsMod;
    const ref = doc(this.db, 'users', this.user.uid, 'personalTrackers', tracker.id);
    const snap = await getDoc(ref);
    const payload = {
      targetAmount: Number(tracker.targetAmount) || 1,
      itemName: tracker.itemName,
      active: Boolean(tracker.active),
      enabled: tracker.enabled !== false,
      startDateIso: tracker.startDateIso || todayIso(),
      updatedAt: serverTimestamp()
    };
    if (!snap.exists()) payload.createdAt = serverTimestamp();
    await setDoc(ref, payload, { merge: true });
  }

  async deletePersonalTracker(trackerId) {
    if (!this.user) return;
    const { doc, deleteDoc } = this.mods.fsMod;
    await deleteDoc(doc(this.db, 'users', this.user.uid, 'personalTrackers', trackerId));
  }

  async setPersonalCompletion(trackerId, dateIso, completed) {
    if (!this.user) return;
    const { doc, getDoc, setDoc, deleteDoc, serverTimestamp } = this.mods.fsMod;
    const ref = doc(this.db, 'users', this.user.uid, 'personalCompletions', `${trackerId}_${dateIso}`);
    if (completed) {
      const snap = await getDoc(ref);
      if (!snap.exists()) {
        await setDoc(ref, { trackerId, dateIso, createdAt: serverTimestamp() });
      }
    } else {
      await deleteDoc(ref);
    }
  }

  async saveGroup(group) {
    if (!this.user) return;
    const { doc, setDoc, serverTimestamp } = this.mods.fsMod;
    const copy = { ...group, updatedAt: serverTimestamp() };
    delete copy.id;
    await setDoc(doc(this.db, 'groupTrackers', group.id), copy, { merge: true });
  }

  async deleteGroup(groupId) {
    if (!this.user) return;
    const { doc, deleteDoc } = this.mods.fsMod;
    await deleteDoc(doc(this.db, 'groupTrackers', groupId));
  }

  async setGroupDayCompletion(group, dateIso, completed) {
    if (!this.user) return;
    const { doc, runTransaction, updateDoc, serverTimestamp } = this.mods.fsMod;
    const uid = this.user.uid;
    const dayRef = doc(this.db, 'groupTrackers', group.id, 'days', dateIso);
    const name = (this.user.displayName || 'Okuyucu').trim().slice(0, 60) || 'Okuyucu';

    await runTransaction(this.db, async (tx) => {
      const snap = await tx.get(dayRef);
      if (!snap.exists()) {
        if (!completed) return;
        tx.set(dayRef, {
          dateIso,
          completedUids: [uid],
          completedNames: { [uid]: name },
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        });
      } else {
        const data = snap.data() || {};
        const existingUids = Array.isArray(data.completedUids) ? data.completedUids : [];
        const existingNames = data.completedNames && typeof data.completedNames === 'object' ? { ...data.completedNames } : {};

        if (completed) {
          if (!existingUids.includes(uid) && existingUids.length < 50) {
            tx.update(dayRef, {
              completedUids: [...existingUids, uid],
              completedNames: { ...existingNames, [uid]: name },
              updatedAt: serverTimestamp()
            });
          }
        } else {
          if (existingUids.includes(uid)) {
            delete existingNames[uid];
            tx.update(dayRef, {
              completedUids: existingUids.filter((id) => id !== uid),
              completedNames: existingNames,
              updatedAt: serverTimestamp()
            });
          }
        }
      }
    });

    if (dateIso === todayIso()) {
      try {
        const gRef = doc(this.db, 'groupTrackers', group.id);
        await updateDoc(gRef, {
          [`memberLastCompletedIso.${uid}`]: completed ? dateIso : '',
          updatedAt: serverTimestamp()
        });
      } catch (_) {
        // Non-fatal metadata update
      }
    }
  }

  async joinGroupByCode(code) {
    if (!this.user) throw new Error('Canlı gruba katılmak için Google ile giriş yapın.');
    const { collection, query, where, getDocs, doc, updateDoc, arrayUnion, serverTimestamp } = this.mods.fsMod;
    const snap = await getDocs(query(collection(this.db, 'groupTrackers'), where('inviteCode', '==', code)));
    if (snap.empty) throw new Error('Bu davet koduna ait grup bulunamadı.');
    const gDoc = snap.docs[0];
    const data = gDoc.data();
    const uid = this.user.uid;
    const existingPositions = Object.values(data.memberPositions || {}).map(Number);
    let nextPos = 1;
    while (existingPositions.includes(nextPos)) nextPos++;
    await updateDoc(doc(this.db, 'groupTrackers', gDoc.id), {
      memberUids: arrayUnion(uid),
      [`memberNames.${uid}`]: this.user.displayName || 'Okuyucu',
      [`memberPositions.${uid}`]: nextPos,
      updatedAt: serverTimestamp()
    });
    return gDoc.id;
  }
}

export function makeNewGroupPayload({ title, unitName, totalParts, participantCount, dailyQuota, isFlexibleMode, targetDays, userId, displayName }) {
  const id = 'grp_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 6);
  return {
    id,
    ownerId: userId,
    inviteCode: generateInviteCode(),
    title: title.trim(),
    unitName: unitName.trim(),
    itemName: title.trim(),
    totalParts: Math.max(1, Number(totalParts) || 100),
    participantCount: Math.max(1, Number(participantCount) || 1),
    dailyQuota: Math.max(1, Number(dailyQuota) || 1),
    isFlexibleMode: Boolean(isFlexibleMode),
    targetDays: Math.max(1, Number(targetDays) || 1),
    startDateIso: todayIso(),
    timeZoneId: Intl.DateTimeFormat().resolvedOptions().timeZone || 'Europe/Istanbul',
    memberUids: [userId],
    adminUids: [userId],
    memberNames: { [userId]: displayName || 'Okuyucu' },
    memberPositions: { [userId]: 1 },
    memberLastCompletedIso: {}
  };
}
