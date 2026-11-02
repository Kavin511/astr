# AstroVeda R8/ProGuard rules for release builds.

# --- kotlinx.serialization ---------------------------------------------------
# Keep @Serializable classes' synthetic Companion + serializer(); models are
# used by the (optional) OkHttp backend client and any JSON we exchange.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.astroveda.**$$serializer { *; }
-keepclassmembers class com.astroveda.** {
    *** Companion;
}

# --- Swiss Ephemeris (Java port) --------------------------------------------
# Pure-Java library invoked reflectively in places; keep it intact.
-keep class de.thmac.swisseph.** { *; }
-dontwarn de.thmac.swisseph.**

# --- Firebase (AI Logic, Auth, App Check) -----------------------------------
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# --- Google Play Billing -----------------------------------------------------
-keep class com.android.billingclient.** { *; }
-dontwarn com.android.billingclient.**

# --- OkHttp / Okio (backend/self-host path) ---------------------------------
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**

# --- Room (via WorkManager) --------------------------------------------------
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# --- Coroutines --------------------------------------------------------------
-dontwarn kotlinx.coroutines.**

# --- Strip verbose logging from release (no debug/info/verbose logs, incl. the
# UID/prompt logs flagged in the release audit). Warnings + errors are kept for
# crash diagnostics. R8 removes these calls (and their arg building) in release.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Keep line numbers for readable crash reports; hide the original file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
