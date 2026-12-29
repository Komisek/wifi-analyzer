# Wi-Fi Analyzer — R8 / ProGuard rules for release builds.
# Compose, AndroidX and Kotlin ship consumer rules; these cover app-specific needs.

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Keep BuildConfig so the About dialog can read versionName.
-keep class cz.wifianalyzer.BuildConfig { *; }

# Domain models are plain Kotlin data; keep names useful if a crash is reported.
-keep class cz.wifianalyzer.domain.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-dontwarn androidx.room.paging.**

# DataStore
-keep class androidx.datastore.** { *; }

# Kotlin coroutines
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Enums used from Compose UI
-keepclassmembers enum cz.wifianalyzer.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
