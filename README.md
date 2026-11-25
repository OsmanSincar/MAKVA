# MAKVA

**KPSS ve AGS hazırlığı için Android çalışma ve soru çözme uygulaması.** MAKVA; çalışma kartlarını, konu bazlı testleri, ilerleme analizlerini ve isteğe bağlı çevrimiçi arkadaş/çok oyunculu özelliklerini tek bir uygulamada birleştirir.

> This is a Kotlin Android study app for KPSS and AGS exam preparation, featuring flashcards, quizzes, progress analytics, and optional Firebase powered social and multiplayer features.

## Özellikler

- Leitner kutusu yaklaşımıyla aralıklı tekrar çalışma kartları
- KPSS ve AGS konularına göre filtrelenebilen soru oturumları
- Haftalık çalışma istatistikleri, konu başarısı, seri ve rozetler
- Room ile cihazda saklanan çalışma verileri
- E-posta ve Google ile Firebase Authentication
- Oturum açıldığında Firestore üzerinden ilerleme eşitleme
- Realtime Database ile arkadaşlar, çevrimiçi durumu, sohbet ve çok oyunculu odalar
- Hesap ve ilişkili bulut verileri için uygulama içi silme akışı

## Teknolojiler

| Alan | Kullanılan teknoloji |
| --- | --- |
| Dil ve arayüz | Kotlin, Android Views, XML, Material Components |
| Uygulama mimarisi | ViewModel, Repository, Kotlin Coroutines ve Flow |
| Yerel veri | Room, SQLite |
| Uzak servisler | Firebase Authentication, Cloud Firestore, Realtime Database, Analytics, Crashlytics |
| Derleme | Gradle Kotlin DSL, Android Gradle Plugin, KSP |

## Mimari genel bakış

Ekranlar `ui` paketinde Fragment ve ViewModel olarak düzenlenir. `MakvaRepository`, çalışma akışlarını ve iş kurallarını Room DAO'ları üzerinden sunar; `data/local` veritabanı modelleri ve başlangıç verilerini, `data/remote` ise Firebase eşitleme ve sosyal oda işlemlerini içerir. Navigation Component ekran geçişlerini yönetir.

```text
UI (Fragments / ViewModels)
             │
       MakvaRepository
        ┌────┴────┐
     Room DAO   Firebase managers
      (local)      (remote)
```

## Gereksinimler

- Android Studio ve Android SDK 36
- JDK 11 veya daha yenisi
- Firebase projesi (uzak servis özelliklerini çalıştırmak için)

## Yerel olarak çalıştırma

1. Depoyu klonlayıp Android Studio'da açın.
2. Firebase Console'dan Android uygulaması oluşturun. Paket adı `com.example.makva` olmalıdır.
3. İndirdiğiniz `google-services.json` dosyasını `app/` klasörüne yerleştirin. Bu yerel dosya `.gitignore` kapsamındadır; kendi Firebase yapılandırmanızı depoya eklemeyin.
4. Firebase Authentication sağlayıcılarını ve Realtime Database'i etkinleştirin. Veritabanı kurallarını dağıtmadan önce `database.rules.json` dosyasını kendi uygulama akışınız için gözden geçirin.
5. Projeyi Android Studio'dan çalıştırın veya Windows'ta `gradlew.bat :app:assembleDebug` komutunu kullanın.

Firebase yapılandırması olmadan yerel çalışma ve kart akışları kullanılabilir; giriş, bulut eşitleme ve çevrimiçi özellikler çalışmaz.

## Proje yapısı

```text
app/src/main/java/com/example/makva/
├── data/
│   ├── local/       # Room, DAO'lar ve başlangıç verileri
│   ├── remote/      # Firebase eşitleme ve sosyal oda yönetimi
│   └── repository/  # Çalışma akışları ve iş kuralları
├── ui/              # Ekranlar, ViewModel'ler ve listeler
└── util/            # Yardımcı bileşenler
```

## Gizlilik

Uygulamanın geliştirme aşamasındaki gizlilik politikası taslağı için [`PRIVACY_POLICY_TR.md`](PRIVACY_POLICY_TR.md) dosyasına bakın. Taslak, mağaza politikası veya yayımlanmış bir gizlilik bildirimi yerine geçmez.

## Lisans

Bu depoya henüz bir açık kaynak lisansı eklenmemiştir. Kodun yeniden kullanımı için depo sahibinden izin alın.
