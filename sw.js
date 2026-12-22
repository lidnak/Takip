const CACHE_NAME = 'okudum-web-v15';
const CORE_ASSETS = [
  './',
  './index.html',
  './styles.css',
  './manifest.json',
  './firebase-config.js',
  './js/presets.js',
  './js/storage.js',
  './js/reader.js',
  './js/customizer.js',
  './js/app.js',
  './assets/icon.jpg',
  './assets/data/cevsen_babs.json',
  './assets/fonts/outfit.ttf',
  './assets/fonts/plus_jakarta_sans.ttf',
  './assets/fonts/amiri_quran.ttf',
  './assets/fonts/amiri.ttf',
  './assets/fonts/scheherazade_new.ttf',
  './assets/fonts/aref_ruqaa.ttf',
  './assets/fonts/lateef.ttf',
  './assets/fonts/noto_naskh_arabic.ttf',
  './assets/textures/paper_parchment.jpg',
  './assets/textures/paper_ottoman.jpg',
  './assets/textures/paper_linen.jpg',
  './assets/textures/paper_night.jpg'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(CORE_ASSETS)).then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    ).then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  const url = new URL(event.request.url);
  if (url.origin !== self.location.origin) return;
  // NEVER intercept Firebase Auth /__/auth/* or /__/firebase/* proxy routes
  if (url.pathname.startsWith('/__/')) return;

  // Network-first for HTML, JS, CSS, JSON so updates (like auth fixes) apply immediately on iOS/Android
  const isCode = event.request.mode === 'navigate'
    || /\.(html|js|css|json)$/i.test(url.pathname)
    || url.pathname.endsWith('/');

  if (isCode) {
    event.respondWith(
      fetch(event.request)
        .then((response) => {
          if (response && response.status === 200) {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(event.request, copy));
          }
          return response;
        })
        .catch(() => caches.match(event.request))
    );
    return;
  }

  // Cache-first for static fonts and paper textures
  event.respondWith(
    caches.match(event.request).then((cached) => {
      if (cached) return cached;
      return fetch(event.request).then((response) => {
        if (response && response.status === 200) {
          const copy = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(event.request, copy));
        }
        return response;
      });
    })
  );
});
