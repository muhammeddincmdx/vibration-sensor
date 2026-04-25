# Titreşim Ölçer Release Checklist

Bu proje market yayınına yaklaşmış durumda, ancak aşağıdaki maddeler tamamlanmadan mağaza yayını yapılmamalı.

## Zorunlu

- Uygulama debug yerine release olarak imzalanmalı.
- Kalıcı bir `keystore` oluşturulmalı ve güvenli yerde saklanmalı.
- Test AdMob kimlikleri gerçek `App ID`, banner ve interstitial reklam birimleriyle değiştirilmeli.
- Gizlilik politikası yayına açık bir URL altında yayınlanmalı.
- Mağaza veri güvenliği / privacy formu doldurulmalı.
- En az bir `versionCode` / `versionName` release mantığı belirlenmeli.

## Kalite

- Android 10, 12, 13 ve 14+ cihazlarda test yapılmalı.
- Sensörsüz cihaz davranışı doğrulanmalı.
- Kalibrasyon açık/kapalı modları uzun kullanımda test edilmeli.
- Uygulama 10+ dakika açık kalarak reklam ve grafik davranışı test edilmeli.
- Dil seçenekleri `system`, `tr`, `en`, `de` için gözden geçirilmeli.

## Mağaza İçeriği

- 512x512 uygulama ikonu
- Özellik grafiği / kapak görseli
- En az 3-5 ekran görüntüsü
- Kısa açıklama
- Uzun açıklama
- Destek e-posta adresi
- Gizlilik politikası bağlantısı

## Teknik Son İşler

- `assembleRelease` ve gerekirse `bundleRelease` akışı kurulmalı.
- İmza bilgileri `gradle.properties` veya yerel güvenli değişkenlerde tutulmalı.
- Çökme takibi için Crashlytics veya benzeri servis eklenmeli.
- İsteğe bağlı: analytics, kullanıcı geri bildirim kanalı, hata raporu bağlantısı.

## Bu repo içinde hazır olanlar

- Çoklu dil seçimi
- Kalibrasyon ayarı
- Canlı ve geçmiş grafik
- Zamanlanmış test reklamları
- Güncel launcher ikon vektörü
