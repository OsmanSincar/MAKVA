# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile


# --- 1. CRASHLYTICS SATIR NUMARALARINI KORU ---
# Hata raporlarında hangi dosya ve satırda çökme olduğunu net görmek için:
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- 2. ROOM DATABASE ENTITY VE DAO KORUMASI ---
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-dontwarn androidx.room.paging.**

# --- 3. MAKVA VERİ MODELLERİ (Firebase & JSON Serialization Koruması) ---
# Realtime DB ve Firestore reflection kullandığı için veri sınıflarının alan adları korunmalı:
-keep class com.example.makva.data.local.** { *; }
-keep class com.example.makva.data.remote.FriendUser { *; }
-keep class com.example.makva.data.remote.ChatMessage { *; }
-keep class com.example.makva.data.remote.RoomPlayer { *; }
-keep class com.example.makva.data.remote.ArenaRoomState { *; }
-keep class com.example.makva.data.repository.QuizQuestion { *; }

# --- 4. MPANDROIDCHART KORUMASI ---
-keep class com.github.mikephil.charting.** { *; }
-dontwarn com.github.mikephil.charting.**

# --- 5. GİZLİLİK: YAYIN (RELEASE) SÜRÜMÜNDE TÜM LOGLARI SİL ---
# APK'yı tersine mühendislikle dinleyenlerin Logcat'ten veri okumasını engeller:
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}