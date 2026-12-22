/**
 * Firebase Web Yapılandırması (Android uygulamasıyla canlı senkronizasyon).
 * Vercel üzerinde aynı alan adı (first-party /__/auth proxy) kullanılarak
 * iPhone Safari, iPhone Chrome ve Samsung Internet izleme engelleri (ITP) aşılır.
 */
window.OKUDUM_FIREBASE_CONFIG = {
  apiKey: "AIzaSyCVeHoB0JgOii9uboyZwstRkodca5EvZ5k",
  authDomain: (window.location.hostname.endsWith('.vercel.app') || window.location.hostname.endsWith('.netlify.app'))
    ? window.location.host
    : "gen-lang-client-0373387260.firebaseapp.com",
  projectId: "gen-lang-client-0373387260",
  storageBucket: "gen-lang-client-0373387260.firebasestorage.app",
  messagingSenderId: "919801736442",
  appId: "1:919801736442:web:8d2d6c99d7c5c00ea0ad43",
  databaseId: "ai-studio-android-okudum-47e4cb04-df52-44ac-a98a-496480cc2407"
};
