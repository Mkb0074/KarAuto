# KarAuto – başlangıç prototipi (0.1.0)

Bu paket, KarAuto'nun ilk Android Studio kaynak projesidir. CarVievo'nun marka, kod veya görsellerini kopyalamaz; benzer kullanım fikrinden hareketle özgün bir başlangıç arayüzü sunar.

## Şu anki kapsam
- Koyu temalı ana ekran
- YouTube bağlantısını cihazdaki uygun uygulamada/tarayıcıda açma
- M3U bağlantısı girişi (şimdilik harici uygulamada açma)
- İnternet radyosu yayın URL'sini harici oynatıcıda açma
- Google Maps'i açma
- Son URL'yi hatırlama
- Basit gece/gündüz tercihi

## Henüz tamamlanmayanlar
- Uygulama içi video/ses oynatıcı ve M3U kanal listesi ayrıştırma
- Xtream Codes desteği
- Gerçek favori listesi yönetimi
- Android Auto MediaBrowserService entegrasyonu ve araç ekranı testleri
- Android Auto'da video: standart Android Auto uygulamalarında desteklenmez.

## Derleme
1. Android Studio'yu bilgisayara kurun.
2. File > Open ile bu klasörü açın.
3. Gradle senkronizasyonunun bitmesini bekleyin.
4. Build > Build Bundle(s) / APK(s) > Build APK(s) seçin.

Bu proje bir kaynak kod prototipidir; hazır APK değildir. Derlemek için Android Studio ve internet bağlantısı gerekir.

## Bilgisayarsız APK oluşturma (GitHub Actions)
1. ZIP içindeki dosyaları GitHub'da oluşturduğunuz boş depoya yükleyin. Gizli bilgi veya IPTV abonelik URL'si eklemeyin.
2. Depoda Actions sekmesini açın.
3. "Build KarAuto APK" iş akışını seçip "Run workflow" düğmesine basın.
4. İşlem başarılı olunca çalıştırma sayfasındaki Artifacts bölümünden `KarAuto-debug-apk` dosyasını indirin.
5. ZIP'i telefonda açın, içindeki `app-debug.apk` dosyasına dokunarak yükleyin.

Not: Bu, imzalanmamış debug APK'dır ve test amaçlıdır. Google Play'e yayımlamak için release imzalama gerekir.
