# NetKeeper release ProGuard/R8 rules.

# OkHttp / Okio: optional TLS providers that are not bundled on Android.
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep enum values used by name (guardian modes are persisted as strings).
-keepclassmembers enum com.netoptimizer.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Kotlin metadata for reflection-free but debugger-friendly crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
