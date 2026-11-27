# Keep line numbers so crash reports stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep annotations and generic signatures used by reflection-based libraries.
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature, Exceptions

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.seamusic.**$$serializer { *; }
-keepclassmembers class com.seamusic.** {
    *** Companion;
}
-keepclasseswithmembers class com.seamusic.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class * { *; }
-keepclassmembers @kotlinx.serialization.Serializable class * { *; }

# Data models accessed via kotlinx.serialization (LRCLIB, artwork APIs, playlist backup).
-keep class com.seamusic.data.remote.** { *; }
-keep interface com.seamusic.data.remote.** { *; }
-keep class com.seamusic.data.backup.** { *; }

# Retrofit / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keepattributes Signature, Exceptions
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep interface com.seamusic.data.remote.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.seamusic.data.local.db.** { *; }
-keep class com.seamusic.data.local.db.*_Impl { *; }
-keep class com.seamusic.data.local.db.dao.*_Impl { *; }
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer
-dontwarn androidx.media3.**
-keep class com.seamusic.playback.PlaybackService { *; }
-keep class com.seamusic.MainActivity { *; }
-keep class com.seamusic.SeaMusicApp { *; }

# Coil
-dontwarn coil3.**

# Compose / coroutines (harmless warnings only)
-dontwarn androidx.compose.**
-dontwarn kotlinx.coroutines.**

# Enum support (values/valueOf via reflection).
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep enum com.seamusic.** { *; }

# Type-safe navigation routes (Compose Navigation) and SavedState.
-keep class com.seamusic.ui.navigation.** { *; }

# Keep inner/nested classes (sealed hierarchies, companions).
-keep class com.seamusic.**$* { *; }
