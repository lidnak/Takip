# Okudum — Web & PWA Sürümü

Bu klasör, **Okudum** Android uygulamasının doğrudan yayınlanabilir, sıfır derleme gerektiren statik Web + PWA sürümüdür.

## Özellikler
- Tek kişilik ve toplu (Sabit / Esnek Mod) okuma takibi, günlük dönen sıra hesaplama ve sıra düzenleme.
- Haftalık / aylık yapışkan takvim ve takvim altı kademeli bulanıklık (progressive blur) efekti.
- Tam ekran **Cevşen-ül Kebir** okuyucu: 100 Bâb + Hatime (Kapanış) Duası, 6 meşhur Arapça hat (Hüsrev Hattı, Klasik Nesih, Medine Hattı, Rik'a, Zarif, Modern), 4 sayfa dokusu, düz/özel arkaplan renkleri ve üst bardaki **ب** butonuyla Arapça / Okunuş / Meal yönetimi.
- **Kur'an-ı Kerim** 30 Cüz / 120 Hizb / 604 sayfa Mushaf rehberi.
- **Canlı Görünüm Stüdyosu** (renkler, kutu ölçüleri, konum, blur ve JSON paylaşımı).
- **PWA** desteği (çevrimdışı çalışma + telefon ana ekranına ekleme).
- İsteğe bağlı **Firebase + Google Girişi** ile Android uygulamasıyla canlı senkronizasyon.

## Çalıştırma / Yayınlama
1. **Yerel test:** `web/` klasörünü herhangi bir statik sunucuyla açın (ör. `npx serve web` veya `python3 -m http.server -d web 8080`).
2. **Ücretsiz yayınlama:** `web/` klasörünü doğrudan **Netlify Drop**, **Vercel**, **GitHub Pages** veya **Firebase Hosting** üzerine yükleyin.
3. **Android ile canlı senkronizasyon (isteğe bağlı):** Firebase Console → Project Settings → Web app bölümündeki yapılandırmayı `firebase-config.js` dosyasına ekleyin veya web uygulamasında **Ayarlar → Firebase Bağla** bölümüne yapıştırın.
