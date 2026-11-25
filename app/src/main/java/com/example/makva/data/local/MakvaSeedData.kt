package com.example.makva.data.local

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

data class CurriculumNode(
    val examType: String,
    val subject: String,
    val topic: String,
    val subTopic: String
)

object MakvaSeedData {

    fun getInitialProgress() = UserProgressEntity(
        id = 1,
        streakCount = 0,
        totalCardsReviewed = 0,
        correctAnswersCount = 0,
        dailyTarget = 15,
        leaguePoints = 0,
        examTarget = "KPSS 2026",
        bossWins = 0
    )

    fun getInitialBadges() = listOf(
        BadgeEntity(1, "7 Günlük Seri", "STREAK_7", 7, 0, false, "#EA580C"),
        BadgeEntity(2, "İlk Boss Zaferi", "BOSS_1", 1, 0, false, "#7C3AED"),
        BadgeEntity(3, "50 Kart Çevirici", "CARDS_150", 50, 0, false, "#10B981"),
        BadgeEntity(4, "30 Günlük Seri", "STREAK_30", 30, 0, false, "#6B7280")
    )

    fun getInitialWeeklyStats() = listOf(
        DailyStatEntity(1, "Pzt", 0),
        DailyStatEntity(2, "Sal", 0),
        DailyStatEntity(3, "Çar", 0),
        DailyStatEntity(4, "Per", 0),
        DailyStatEntity(5, "Cum", 0),
        DailyStatEntity(6, "Cmt", 0),
        DailyStatEntity(7, "Paz", 0)
    )

    // Python TAXONOMY_MATRIX (2026-2027 Eksiksiz KPSS & AGS) ile %100 Birebir Aynı Katalog
    private fun getMasterCurriculumCatalog(): List<CurriculumNode> = listOf(
        // ==================== KPSS - TARİH ====================
        CurriculumNode("KPSS", "Tarih", "İslamiyet Öncesi Türk Tarihi", "Orta Asya Kültür Merkezleri ve İskitler"),
        CurriculumNode("KPSS", "Tarih", "İslamiyet Öncesi Türk Tarihi", "Asya Hun, Göktürk ve Uygur Devletleri Siyasi Tarihi"),
        CurriculumNode("KPSS", "Tarih", "İslamiyet Öncesi Türk Tarihi", "Diğer Türk Devlet ve Toplulukları (Avarlar, Hazarlar, Kırgızlar vb.)"),
        CurriculumNode("KPSS", "Tarih", "İslamiyet Öncesi Türk Tarihi", "İslamiyet Öncesi Devlet Yönetimi, Ordu, Hukuk ve Sosyal Hayat"),
        CurriculumNode("KPSS", "Tarih", "İslamiyet Öncesi Türk Tarihi", "İslamiyet Öncesi Din, İnanış, Bilim, Sanat ve Edebiyat"),

        CurriculumNode("KPSS", "Tarih", "İlk Türk-İslam Devletleri ve Türkiye Tarihi", "Karahanlılar, Gazneliler ve Mısır'da Kurulan Türk Devletleri"),
        CurriculumNode("KPSS", "Tarih", "İlk Türk-İslam Devletleri ve Türkiye Tarihi", "Büyük Selçuklu Devleti Siyasi Tarihi"),
        CurriculumNode("KPSS", "Tarih", "İlk Türk-İslam Devletleri ve Türkiye Tarihi", "İlk Türk-İslam Devletlerinde Kültür, Medeniyet ve Bilim İnsanları"),
        CurriculumNode("KPSS", "Tarih", "İlk Türk-İslam Devletleri ve Türkiye Tarihi", "Anadolu'da Kurulan İlk Türk Beylikleri"),
        CurriculumNode("KPSS", "Tarih", "İlk Türk-İslam Devletleri ve Türkiye Tarihi", "Türkiye Selçuklu Devleti Siyasi Tarihi ve Kösedağ Süreci"),
        CurriculumNode("KPSS", "Tarih", "İlk Türk-İslam Devletleri ve Türkiye Tarihi", "İkinci Anadolu Beylikleri ve Türkiye Tarihi Kültür-Medeniyeti"),

        CurriculumNode("KPSS", "Tarih", "Osmanlı Devleti Siyasi Tarihi", "Osmanlı Kuruluş Dönemi (1299-1453)"),
        CurriculumNode("KPSS", "Tarih", "Osmanlı Devleti Siyasi Tarihi", "Osmanlı Yükselme (Dünya Gücü) Dönemi (1453-1579)"),
        CurriculumNode("KPSS", "Tarih", "Osmanlı Devleti Siyasi Tarihi", "XVII. Yüzyıl Osmanlı Duraklama Dönemi (İsyanlar ve Islahatlar)"),
        CurriculumNode("KPSS", "Tarih", "Osmanlı Devleti Siyasi Tarihi", "XVIII. Yüzyıl Osmanlı Gerileme Dönemi (Savaşlar ve Islahatlar)"),
        CurriculumNode("KPSS", "Tarih", "Osmanlı Devleti Siyasi Tarihi", "XIX. Yüzyıl Osmanlı Dağılma Dönemi Siyasi Olayları"),
        CurriculumNode("KPSS", "Tarih", "Osmanlı Devleti Siyasi Tarihi", "Osmanlı Demokratikleşme ve Islahat Hareketleri (II. Mahmut, Tanzimat, Islahat, Meşrutiyet)"),

        CurriculumNode("KPSS", "Tarih", "Osmanlı Kültür ve Medeniyeti", "Osmanlı Devlet Yönetimi (Merkez ve Taşra Teşkilatı)"),
        CurriculumNode("KPSS", "Tarih", "Osmanlı Kültür ve Medeniyeti", "Osmanlı Ordu ve Hukuk Sistemi"),
        CurriculumNode("KPSS", "Tarih", "Osmanlı Kültür ve Medeniyeti", "Osmanlı Toprak Sistemi, Sosyal Hayat ve Vakıflar"),
        CurriculumNode("KPSS", "Tarih", "Osmanlı Kültür ve Medeniyeti", "Osmanlı Ekonomi, Maliye ve Vergi Sistemi"),
        CurriculumNode("KPSS", "Tarih", "Osmanlı Kültür ve Medeniyeti", "Osmanlı Eğitim Kurumları, Bilim İnsanları, Sanat ve Mimari"),

        CurriculumNode("KPSS", "Tarih", "XX. Yüzyıl Başlarında Osmanlı ve I. Dünya Savaşı", "Trablusgarp ve Balkan Savaşları"),
        CurriculumNode("KPSS", "Tarih", "XX. Yüzyıl Başlarında Osmanlı ve I. Dünya Savaşı", "I. Dünya Savaşı Başlangıcı, Cepheler ve Sonuçları"),
        CurriculumNode("KPSS", "Tarih", "XX. Yüzyıl Başlarında Osmanlı ve I. Dünya Savaşı", "Mondros Ateşkes Antlaşması, İşgaller ve Cemiyetler"),

        CurriculumNode("KPSS", "Tarih", "Millî Mücadele Dönemi", "Millî Mücadele Hazırlık Dönemi (Genelgeler ve Kongreler)"),
        CurriculumNode("KPSS", "Tarih", "Millî Mücadele Dönemi", "Son Osmanlı Mebusan Meclisi ve Misak-ı Millî"),
        CurriculumNode("KPSS", "Tarih", "Millî Mücadele Dönemi", "I. TBMM Dönemi, Ayaklanmalar ve Sevr Antlaşması"),
        CurriculumNode("KPSS", "Tarih", "Millî Mücadele Dönemi", "Kurtuluş Savaşı Doğu ve Güney Cepheleri"),
        CurriculumNode("KPSS", "Tarih", "Millî Mücadele Dönemi", "Kurtuluş Savaşı Batı Cephesi Savaşları (İnönü, Sakarya, Büyük Taarruz)"),
        CurriculumNode("KPSS", "Tarih", "Millî Mücadele Dönemi", "Mudanya Ateşkes Antlaşması ve Lozan Barış Antlaşması"),

        CurriculumNode("KPSS", "Tarih", "Atatürk İlke ve İnkılapları", "Atatürk İlkeleri (Cumhuriyetçilik, Milliyetçilik, Halkçılık, Devletçilik, Laiklik, İnkılapçılık)"),
        CurriculumNode("KPSS", "Tarih", "Atatürk İlke ve İnkılapları", "Siyasi ve Hukuk Alanında Yapılan İnkılaplar"),
        CurriculumNode("KPSS", "Tarih", "Atatürk İlke ve İnkılapları", "Eğitim ve Kültür Alanında Yapılan İnkılaplar"),
        CurriculumNode("KPSS", "Tarih", "Atatürk İlke ve İnkılapları", "Toplumsal Hayat ve Ekonomi Alanında Yapılan İnkılaplar"),

        CurriculumNode("KPSS", "Tarih", "Cumhuriyet Dönemi İç ve Dış Politika", "Atatürk Dönemi İç Politika (Çok Partili Hayat Denemeleri ve Olaylar)"),
        CurriculumNode("KPSS", "Tarih", "Cumhuriyet Dönemi İç ve Dış Politika", "Atatürk Dönemi Türk Dış Politikası (1923-1938)"),

        CurriculumNode("KPSS", "Tarih", "Çağdaş Türk ve Dünya Tarihi", "İki Savaş Arası Dönemde Dünya ve Türkiye"),
        CurriculumNode("KPSS", "Tarih", "Çağdaş Türk ve Dünya Tarihi", "II. Dünya Savaşı ve Türkiye'nin Politikası"),
        CurriculumNode("KPSS", "Tarih", "Çağdaş Türk ve Dünya Tarihi", "Soğuk Savaş Dönemi (1945-1960) Dünya ve Türkiye"),
        CurriculumNode("KPSS", "Tarih", "Çağdaş Türk ve Dünya Tarihi", "Yumuşama (Detant) Dönemi ve Kıbrıs Meselesi"),
        CurriculumNode("KPSS", "Tarih", "Çağdaş Türk ve Dünya Tarihi", "Küreselleşen Dünya, SSCB'nin Dağılması ve Türk Cumhuriyetleri"),

        // ==================== KPSS - COĞRAFYA ====================
        CurriculumNode("KPSS", "Coğrafya", "Türkiye'nin Coğrafi Konumu", "Türkiye'nin Matematik (Mutlak) Konumu ve Sonuçları"),
        CurriculumNode("KPSS", "Coğrafya", "Türkiye'nin Coğrafi Konumu", "Türkiye'nin Özel (Göreceli) Konumu, Sınırlar ve Komşular"),

        CurriculumNode("KPSS", "Coğrafya", "Türkiye'nin Yer Şekilleri ve Toprakları", "Türkiye'nin Jeolojik Geçmişi, Dağları, Ovaları ve Platoları"),
        CurriculumNode("KPSS", "Coğrafya", "Türkiye'nin Yer Şekilleri ve Toprakları", "Akarsular, Göller ve Yer Altı Suları"),
        CurriculumNode("KPSS", "Coğrafya", "Türkiye'nin Yer Şekilleri ve Toprakları", "Kıyı Tipleri, Karstik Şekiller, Buzullar ve Dış Kuvvetler"),
        CurriculumNode("KPSS", "Coğrafya", "Türkiye'nin Yer Şekilleri ve Toprakları", "Türkiye'de Toprak Tipleri, Doğal Afetler ve Çevre Sorunları"),

        CurriculumNode("KPSS", "Coğrafya", "Türkiye'nin İklimi ve Bitki Örtüsü", "Türkiye'de İklim Elemanları (Sıcaklık, Basınç, Rüzgar, Nem ve Yağış)"),
        CurriculumNode("KPSS", "Coğrafya", "Türkiye'nin İklimi ve Bitki Örtüsü", "Türkiye'de Görülen İklim Tipleri ve Bitki Örtüsü (Endemik ve Relikt Bitkiler)"),

        CurriculumNode("KPSS", "Coğrafya", "Nüfus, Göç ve Yerleşme", "Türkiye'de Nüfusun Dağılışı, Sayımlar ve Nüfus Politikaları"),
        CurriculumNode("KPSS", "Coğrafya", "Nüfus, Göç ve Yerleşme", "Nüfusun Yapısal Özellikleri ve Türkiye'de Göçler"),
        CurriculumNode("KPSS", "Coğrafya", "Nüfus, Göç ve Yerleşme", "Türkiye'de Kırsal ve Kentsel Yerleşme Tipleri ile Meskenler"),

        CurriculumNode("KPSS", "Coğrafya", "Tarım, Hayvancılık ve Ormancılık", "Türkiye'de Tarımı Etkileyen Faktörler ve Tarım Yöntemleri"),
        CurriculumNode("KPSS", "Coğrafya", "Tarım, Hayvancılık ve Ormancılık", "Türkiye'de Tarım Ürünlerinin Dağılışı"),
        CurriculumNode("KPSS", "Coğrafya", "Tarım, Hayvancılık ve Ormancılık", "Türkiye'de Hayvancılık, Balıkçılık ve Ormancılık Faaliyetleri"),

        CurriculumNode("KPSS", "Coğrafya", "Madenler ve Enerji Kaynakları", "Türkiye'de Metalik ve Metal Dışı Madenlerin Dağılışı"),
        CurriculumNode("KPSS", "Coğrafya", "Madenler ve Enerji Kaynakları", "Yenilenebilir ve Yenilenemeyen Enerji Kaynakları ve Santraller"),

        CurriculumNode("KPSS", "Coğrafya", "Sanayi, Ulaşım, Ticaret ve Turizm", "Türkiye'de Sanayi Kollarının Dağılışı ve Organize Sanayi"),
        CurriculumNode("KPSS", "Coğrafya", "Sanayi, Ulaşım, Ticaret ve Turizm", "Türkiye'de Ulaşım Ağları (Kara, Demir, Deniz, Hava ve Boru Hatları)"),
        CurriculumNode("KPSS", "Coğrafya", "Sanayi, Ulaşım, Ticaret ve Turizm", "Türkiye'de İç-Dış Ticaret, Turizm Varlıkları ve Bölgesel Kalkınma Projeleri (GAP, DOKAP vb.)"),

        // ==================== KPSS - VATANDAŞLIK ====================
        CurriculumNode("KPSS", "Vatandaşlık", "Temel Hukuk Kavramları", "Sosyal Hayat Kuralları, Hukuk Kuralları ve Yaptırım Türleri"),
        CurriculumNode("KPSS", "Vatandaşlık", "Temel Hukuk Kavramları", "Hukukun Kaynakları, Normlar Hiyerarşisi ve Hukuk Dalları"),
        CurriculumNode("KPSS", "Vatandaşlık", "Temel Hukuk Kavramları", "Hak Kavramı, Kişilik, Fiil Ehliyeti, Hısımlık ve Borçlar/Medeni Hukuk Temelleri"),

        CurriculumNode("KPSS", "Vatandaşlık", "Anayasa Hukuku ve Temel Haklar", "Devlet Biçimleri, Demokrasi Tipleri ve Türk Anayasa Tarihi (1876-1961)"),
        CurriculumNode("KPSS", "Vatandaşlık", "Anayasa Hukuku ve Temel Haklar", "1982 Anayasasının Temel İlkeleri ve Değiştirilemez Hükümler"),
        CurriculumNode("KPSS", "Vatandaşlık", "Anayasa Hukuku ve Temel Haklar", "Temel Hak ve Hürriyetler (Kişi Hakları, Sosyal Haklar, Siyasi Haklar)"),

        CurriculumNode("KPSS", "Vatandaşlık", "Yasama, Yürütme ve Yargı", "Yasama: TBMM'nin Yapısı, Seçimler, Görevleri ve Parlamento Kararları"),
        CurriculumNode("KPSS", "Vatandaşlık", "Yasama, Yürütme ve Yargı", "Yürütme: Cumhurbaşkanı, Görevleri, CB Kararnameleri ve Olağanüstü Hal"),
        CurriculumNode("KPSS", "Vatandaşlık", "Yasama, Yürütme ve Yargı", "Yargı: Yüksek Mahkemeler (Anayasa Mahkemesi, Yargıtay, Danıştay, Uyuşmazlık) ve HSK"),

        CurriculumNode("KPSS", "Vatandaşlık", "İdare Hukuku", "İdare Hukukunun İlkeleri, İdarenin Bütünlüğü (Hiyerarşi ve İdari Vesayet)"),
        CurriculumNode("KPSS", "Vatandaşlık", "İdare Hukuku", "Merkezden Yönetim (Başkent ve Taşra) ve Yerinden Yönetim (Mahalli ve Hizmet)"),
        CurriculumNode("KPSS", "Vatandaşlık", "İdare Hukuku", "657 Sayılı Devlet Memurları Kanunu (Giriş, Ödevler, Haklar, Yasaklar, Disiplin)"),

        // ==================== KPSS - TÜRKÇE & MATEMATİK & GÜNCEL ====================
        CurriculumNode("KPSS", "Türkçe", "Anlam Bilgisi", "Sözcükte ve Söz Öbeklerinde Anlam"),
        CurriculumNode("KPSS", "Türkçe", "Anlam Bilgisi", "Cümlede Anlam, İlişkiler ve Yorum"),
        CurriculumNode("KPSS", "Türkçe", "Anlam Bilgisi", "Paragrafta Anlam, Yapı ve Anlatım Biçimleri"),
        CurriculumNode("KPSS", "Türkçe", "Dil Bilgisi ve Yazım", "Ses Bilgisi ve Sözcükte Yapı (Ek-Kök)"),
        CurriculumNode("KPSS", "Türkçe", "Dil Bilgisi ve Yazım", "Sözcük Türleri (İsim, Sıfat, Zamir, Zarf, Edat, Bağlaç, Fiil, Fiilimsiler)"),
        CurriculumNode("KPSS", "Türkçe", "Dil Bilgisi ve Yazım", "Cümlenin Ögeleri, Cümle Türleri ve Anlatım Bozuklukları"),
        CurriculumNode("KPSS", "Türkçe", "Dil Bilgisi ve Yazım", "Yazım Kuralları ve Noktalama İşaretleri"),

        CurriculumNode("KPSS", "Matematik", "Sayılar ve Cebir", "Temel Kavramlar, Basamak Analizi ve Bölünebilme"),
        CurriculumNode("KPSS", "Matematik", "Sayılar ve Cebir", "Rasyonel Sayılar, Üslü ve Köklü İfadeler"),
        CurriculumNode("KPSS", "Matematik", "Sayılar ve Cebir", "Çarpanlara Ayırma, Denklem Çözme ve Eşitsizlikler"),
        CurriculumNode("KPSS", "Matematik", "Problemler ve Veri", "Sayı, Kesir ve Yaş Problemleri"),
        CurriculumNode("KPSS", "Matematik", "Problemler ve Veri", "Yüzde, Kar-Zarar, Karışım ve Faiz Problemleri"),
        CurriculumNode("KPSS", "Matematik", "Problemler ve Veri", "Hareket (Hız) ve İşçi Problemleri"),
        CurriculumNode("KPSS", "Matematik", "Problemler ve Veri", "Kümeler, Fonksiyonlar, Olasılık ve Tablo-Grafik Yorumlama"),

        CurriculumNode("KPSS", "Güncel Bilgiler", "Türkiye ve Dünya Gündemi", "Uluslararası Kuruluşlar (BM, NATO, AB, Türk Devletleri Teşkilatı vb.)"),
        CurriculumNode("KPSS", "Güncel Bilgiler", "Türkiye ve Dünya Gündemi", "Türkiye'nin Milli Teknoloji, Savunma ve Kalkınma Projeleri"),
        CurriculumNode("KPSS", "Güncel Bilgiler", "Türkiye ve Dünya Gündemi", "Kültür, Sanat, Edebiyat, UNESCO Mirasları ve Bilimsel Gelişmeler"),

        // ==================== AGS MÜFREDATI ====================
        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Eğitim Bilimlerinin Temelleri", "Eğitimin Temel Kavramları (Formal, İnformal, Kültürleme) ve İşlevleri"),
        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Eğitim Bilimlerinin Temelleri", "Eğitimin Felsefi Temelleri ve Eğitim Akımları (Daimicilik, Esasicilik, İlerlemecilik, Yeniden Kurmacılık)"),
        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Eğitim Bilimlerinin Temelleri", "Eğitimin Toplumsal, Psikolojik, Ekonomik ve Politik Temelleri"),
        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Eğitim Bilimlerinin Temelleri", "Türk Eğitim Tarihi ve Cumhuriyet Dönemi Eğitim Politikaları"),

        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Türk Millî Eğitim Sistemi ve Maarif Modeli", "Türk Millî Eğitim Sisteminin Genel Yapısı (Örgün ve Yaygın Eğitim Kademeleri)"),
        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Türk Millî Eğitim Sistemi ve Maarif Modeli", "Türkiye Yüzyılı Maarif Modeli: Öğrenci Profili ve Erdem-Değer-Eylem Çerçevesi"),
        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Türk Millî Eğitim Sistemi ve Maarif Modeli", "Türkiye Yüzyılı Maarif Modeli: Beceri Bütünleşik Yapı ve Okuryazarlık Türleri"),
        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Türk Millî Eğitim Sistemi ve Maarif Modeli", "Eğitimde Güncel Yaklaşımlar, Dijitalleşme, Yapay Zeka ve 21. Yüzyıl Becerileri"),

        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Eğitim Araştırmaları, Etik ve Kapsayıcı Eğitim", "Öğretmenlik Meslek Etiği ve Etik İlkeler"),
        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Eğitim Araştırmaları, Etik ve Kapsayıcı Eğitim", "Kapsayıcı Eğitim, Dezavantajlı Gruplar ve Okul Güvenliği"),
        CurriculumNode("AGS", "Eğitimin Temelleri ve Türk Millî Eğitim Sistemi", "Eğitim Araştırmaları, Etik ve Kapsayıcı Eğitim", "Eğitimde Bilimsel Araştırma Yöntemleri ve Veri Okuryazarlığı"),

        CurriculumNode("AGS", "Mevzuat", "Anayasa ve Temel Haklar", "1982 Anayasası: Başlangıç, Genel Esaslar ve Devletin Temel Nitelikleri"),
        CurriculumNode("AGS", "Mevzuat", "Anayasa ve Temel Haklar", "1982 Anayasası: Temel Hak ve Ödevler (Özellikle Eğitim ve Öğrenim Hakkı)"),
        CurriculumNode("AGS", "Mevzuat", "Anayasa ve Temel Haklar", "1982 Anayasası: Yasama, Yürütme ve Yargı Organları"),

        CurriculumNode("AGS", "Mevzuat", "1739 ve 222 Sayılı Eğitim Kanunları", "1739 Sayılı Millî Eğitim Temel Kanunu: Genel/Özel Amaçlar ve 14 Temel İlke"),
        CurriculumNode("AGS", "Mevzuat", "1739 ve 222 Sayılı Eğitim Kanunları", "1739 Sayılı Kanun: Okul Kademeleri ve Öğretmenlik Mesleği Hükümleri"),
        CurriculumNode("AGS", "Mevzuat", "1739 ve 222 Sayılı Eğitim Kanunları", "222 Sayılı İlköğretim ve Eğitim Kanunu: Mecburi Çağ, Kayıt-Kabul, Devam ve İdari Cezalar"),

        CurriculumNode("AGS", "Mevzuat", "7528 Sayılı ÖMK, 657 DMK ve 1 Sayılı CBK", "7528 Sayılı Öğretmenlik Mesleği Kanunu (ÖMK): Millî Eğitim Akademisi ve Hazırlık Eğitimi"),
        CurriculumNode("AGS", "Mevzuat", "7528 Sayılı ÖMK, 657 DMK ve 1 Sayılı CBK", "7528 Sayılı ÖMK: Öğretmenlerin Hakları, Kariyer Basamakları (Uzman/Başöğretmen) ve Disiplin"),
        CurriculumNode("AGS", "Mevzuat", "7528 Sayılı ÖMK, 657 DMK ve 1 Sayılı CBK", "657 Sayılı Devlet Memurları Kanunu: Ödevler, Haklar, Yasaklar ve Disiplin Cezaları"),
        CurriculumNode("AGS", "Mevzuat", "7528 Sayılı ÖMK, 657 DMK ve 1 Sayılı CBK", "1 Sayılı Cumhurbaşkanlığı Kararnamesi (MEB Teşkilat ve Görevleri) ve Dilekçe/Bilgi Edinme Hakkı"),

        CurriculumNode("AGS", "AGS Tarih", "İslamiyet Öncesi ve İlk Türk-İslam Tarihi", "İslamiyet Öncesi Türk Devletleri Siyasi ve Kültür Tarihi"),
        CurriculumNode("AGS", "AGS Tarih", "İslamiyet Öncesi ve İlk Türk-İslam Tarihi", "İlk Türk-İslam Devletleri ve Türkiye Selçuklu Tarihi"),
        CurriculumNode("AGS", "AGS Tarih", "Osmanlı Tarihi ve Islahatlar", "Osmanlı Devleti Siyasi Tarihi ve Devlet Teşkilatı"),
        CurriculumNode("AGS", "AGS Tarih", "Osmanlı Tarihi ve Islahatlar", "Osmanlı Kültür, Medeniyet, Eğitim Kurumları ve Maarif Islahatları"),
        CurriculumNode("AGS", "AGS Tarih", "Millî Mücadele ve İnkılap Tarihi", "Millî Mücadele Hazırlık Dönemi, Kongreler ve Cepheler"),
        CurriculumNode("AGS", "AGS Tarih", "Millî Mücadele ve İnkılap Tarihi", "Atatürk İlkeleri, Cumhuriyet Dönemi Eğitim-Kültür İnkılapları ve Çağdaş Türk Tarihi"),

        CurriculumNode("AGS", "AGS Türkiye Coğrafyası", "Fiziki Coğrafya ve Doğal Afetler", "Türkiye'nin Coğrafi Konumu ve Yer Şekilleri (Dağ, Ova, Plato, Akarsu, Göl)"),
        CurriculumNode("AGS", "AGS Türkiye Coğrafyası", "Fiziki Coğrafya ve Doğal Afetler", "Türkiye'nin İklimi, Bitki Örtüsü, Toprakları ve Doğal Afetler"),
        CurriculumNode("AGS", "AGS Türkiye Coğrafyası", "Beşeri ve Ekonomik Coğrafya", "Türkiye'de Nüfus, Göç ve Yerleşme Coğrafyası"),
        CurriculumNode("AGS", "AGS Türkiye Coğrafyası", "Beşeri ve Ekonomik Coğrafya", "Türkiye'de Tarım, Hayvancılık, Madenler, Enerji, Sanayi, Ulaşım ve Turizm"),

        CurriculumNode("AGS", "Sözel ve Sayısal Yetenek", "Sözel Yetenek ve Mantık", "Sözcükte, Cümlede ve Paragrafta Anlam ve Çıkarım"),
        CurriculumNode("AGS", "Sözel ve Sayısal Yetenek", "Sözel Yetenek ve Mantık", "Sözel Mantık ve Muhakeme (Sıralama, Eşleştirme ve Tablo Kurgulama)"),
        CurriculumNode("AGS", "Sözel ve Sayısal Yetenek", "Sayısal Yetenek ve Mantık", "Temel Matematiksel İşlemler, Sayı Çözümleme ve Denklemler"),
        CurriculumNode("AGS", "Sözel ve Sayısal Yetenek", "Sayısal Yetenek ve Mantık", "Oran-Orantı, Yüzde, Hareket ve Günlük Hayat Problemleri"),
        CurriculumNode("AGS", "Sözel ve Sayısal Yetenek", "Sayısal Yetenek ve Mantık", "Sayısal Mantık, Örüntüler ve Tablo-Grafik Okuma")
    )

    fun buildTopicId(examType: String, subject: String, topicName: String, subTopicName: String): Int {
        val key = "${examType.uppercase().trim()}|${subject.trim()}|${topicName.trim()}|${subTopicName.trim()}"
        return abs(key.hashCode() % 100000000) + 1
    }

    fun loadFromJson(context: Context): Pair<List<TopicEntity>, List<CardEntity>> {
        val catalog = getMasterCurriculumCatalog()
        val topicsMap = linkedMapOf<Int, TopicEntity>()
        val topicQuestionCounts = mutableMapOf<Int, Int>()
        val cards = mutableListOf<CardEntity>()
        val now = System.currentTimeMillis()

        catalog.forEach { node ->
            val id = buildTopicId(node.examType, node.subject, node.topic, node.subTopic)
            topicsMap[id] = TopicEntity(
                id = id,
                examType = node.examType,
                subjectName = node.subject,
                topicName = node.topic,
                subTopicName = node.subTopic,
                questionCount = 0,
                successRate = 0,
                totalAnswered = 0,
                correctAnswers = 0
            )
        }

        try {
            val jsonString = context.assets.open("makva_seed_data.json")
                .bufferedReader()
                .use { it.readText().trim() }

            val questionsArray = if (jsonString.startsWith("[")) {
                JSONArray(jsonString)
            } else {
                val rootObj = JSONObject(jsonString)
                rootObj.optJSONArray("cards") ?: JSONArray()
            }

            for (i in 0 until questionsArray.length()) {
                val obj = questionsArray.getJSONObject(i)

                val externalId = obj.optString("id", "q_$i")
                val examType = obj.optString("exam_type", "KPSS").uppercase().trim()
                val rawSubject = obj.optString("subject", "Tarih").trim()
                // Eski JSON'da "Türkiye Coğrafyası" yazıyorsa KPSS'de "Coğrafya"ya normalize et
                val subject = if (examType == "KPSS" && rawSubject == "Türkiye Coğrafyası") "Coğrafya" else rawSubject
                val topicName = obj.optString("topic", "Genel Konu").trim()
                val rawSubTopic = obj.optString("sub_topic", "").trim()

                val subTopicName = if (rawSubTopic.isNotBlank()) {
                    rawSubTopic
                } else {
                    catalog.firstOrNull {
                        it.examType.equals(examType, true) &&
                                it.subject.equals(subject, true) &&
                                it.topic.contains(topicName.take(12), true)
                    }?.subTopic ?: topicName
                }

                val questionText = obj.optString("question_text", obj.optString("question", ""))
                val generatedTopicId = buildTopicId(examType, subject, topicName, subTopicName)

                topicQuestionCounts[generatedTopicId] = (topicQuestionCounts[generatedTopicId] ?: 0) + 1

                if (!topicsMap.containsKey(generatedTopicId)) {
                    topicsMap[generatedTopicId] = TopicEntity(
                        id = generatedTopicId,
                        examType = examType,
                        subjectName = subject,
                        topicName = topicName,
                        subTopicName = subTopicName,
                        questionCount = 1,
                        successRate = 0,
                        totalAnswered = 0,
                        correctAnswers = 0
                    )
                }

                val optionsObj = obj.optJSONObject("options")
                val correctLetter = obj.optString("correct_answer", "").trim()

                val correctAnswerText = if (optionsObj != null && correctLetter.isNotEmpty()) {
                    optionsObj.optString(correctLetter, correctLetter)
                } else {
                    obj.optString("answer", "")
                }

                // ESTETİK DÜZELTME: Soru kartının üstünde devasa 3 satırlık başlık çıkmaması için
                // sadece "Ders • Kısa Konu" (Maks 32 karakter) kaydediyoruz!
                val shortTopic = if (topicName.length > 22) topicName.take(20).trim() + "…" else topicName
                val compactBadgeTitle = "$subject • $shortTopic"

                cards.add(
                    CardEntity(
                        externalId = externalId,
                        examType = examType,
                        subjectName = subject,
                        topicId = generatedTopicId,
                        topicTitle = compactBadgeTitle,
                        question = questionText,
                        answer = correctAnswerText,
                        optionsJson = optionsObj?.toString() ?: "",
                        leitnerBox = 1,
                        nextReviewDate = now
                    )
                )
            }

            val finalTopics = topicsMap.values.map { t ->
                t.copy(questionCount = topicQuestionCounts[t.id] ?: 0)
            }
            return Pair(finalTopics, cards)
        } catch (e: Exception) {
            Log.e("MakvaSeed", "JSON Okuma Hatası: ${e.message}", e)
            return Pair(topicsMap.values.toList(), emptyList())
        }
    }

    fun extractFourOptions(card: CardEntity): List<String> {
        if (card.optionsJson.isBlank()) return emptyList()
        return try {
            val obj = JSONObject(card.optionsJson)
            val allOptions = mutableListOf<String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val text = obj.optString(k, "")
                if (text.isNotBlank()) allOptions.add(text)
            }
            val distractors = allOptions.filter { it != card.answer }.shuffled().take(3)
            (distractors + card.answer).shuffled()
        } catch (e: Exception) {
            emptyList()
        }
    }
}