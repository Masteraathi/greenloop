# GreenLoop R8 / ProGuard Obfuscation & Shrinking Rules
-repackageclasses 'o'
-allowaccessmodification
-optimizationpasses 3
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Strip verbose/debug/info logs from release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Kotlinx Serialization
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.Annotations.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.greenloop.domain.**$$serializer { *; }
-keepclassmembers class com.greenloop.domain.** {
    *** Companion;
}
-keepclasseswithmembers class com.greenloop.domain.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room & Hilt
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-keep class dagger.hilt.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
