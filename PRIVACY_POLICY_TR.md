# MAKVA Gizlilik Politikası (Yayın öncesi taslak)

**Son güncelleme:** 5 Kasım 2026  
**Veri sorumlusu ve iletişim:** [Geliştirici adınızı ve iletişim e-postanızı ekleyin]

MAKVA, KPSS ve AGS sınavlarına hazırlık için soru çözme, çalışma kartları ve isteğe bağlı sosyal/çok oyunculu özellikler sunar.

## İşlenen bilgiler

- Hesap oluşturup giriş yaptığınızda Firebase Authentication e-posta adresinizi ve hesap kimliğinizi işler. İsim ve Google hesabı profil bilgileri, tercih ettiğiniz giriş yöntemine göre kullanılabilir.
- Çalışma ilerlemesi, sınav hedefi, puanlar ve rozetler cihazda saklanır. Hesapla bulut eşitlemesi kullanıldığında bu verilerin bir bölümü Firebase Firestore'daki kullanıcı belgesine kaydedilir.
- Arkadaş kodu, çevrimiçi durumu, arkadaşlık, oda, davet ve sohbet özellikleri kullanıldığında bunlara ait bilgiler Firebase Realtime Database'de işlenir.
- Uygulamada Firebase Analytics ve Crashlytics SDK'ları bulunur. Kullanıma ve SDK yapılandırmasına bağlı olarak uygulama etkileşimleri, cihaz/uygulama tanılama bilgileri ve çökme kayıtları işlenebilir.

## Kullanım amaçları

Bilgiler oturum açma, ilerlemeyi cihazlar arasında eşitleme, arkadaşlık ve çok oyunculu özellikleri çalıştırma, uygulama güvenilirliğini ölçme ve hataları gidermek için kullanılır.

## Saklama ve silme

Çalışma kartları ve cihazdaki ilerleme, uygulama verileri silinene veya uygulama kaldırılana kadar cihazda kalabilir. Buluta aktarılan bilgiler, hesap silme talebine kadar saklanır. Hesap silme özelliği, hesaba bağlı uygulama verilerini ve Firebase hesabını silmek için tasarlanmıştır; yedeklerde kalan kopyalar hizmet sağlayıcıların saklama sürelerine tabi olabilir.

Hesabınızı uygulamadaki **Hesabımı ve Verilerimi Kalıcı Olarak Sil** seçeneğinden silebilirsiniz. Erişim, düzeltme veya silme talepleri için yukarıdaki iletişim adresini kullanın.

## Üçüncü taraf hizmetleri

Kimlik doğrulama, bulut verisi, analiz ve çökme raporlaması Google Firebase hizmetleriyle sağlanır. Bu hizmetlerin kendi gizlilik koşulları ve altyapı saklama uygulamaları bulunur. MAKVA, kullanıcı verilerini reklam amacıyla satmaz.

## Çocukların gizliliği

MAKVA çocuklara yönelik tasarlanmamıştır. Çocuğunuzun kişisel verilerinin işlendiğini düşünüyorsanız lütfen geliştirici iletişim adresinden bize ulaşın.

## Değişiklikler

Bu politika güncellendiğinde yeni sürüm uygulama ve yayınlanan politika sayfasında duyurulur.

---

**Yayın notu:** Bu taslak kamuya açık bir web sayfasında yayımlanmadan ve geliştirici iletişim bilgileri eklenmeden mağaza politikası URL'si olarak kullanılamaz. Firebase Analytics/Crashlytics ayarları ve Google Play Data safety beyanı, gerçek SDK davranışıyla ayrıca eşleştirilmelidir.
