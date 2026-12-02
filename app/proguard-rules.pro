# R8 is on for release builds (v0.1.91): it shrinks unused code but does not rename anything,
# so stack traces, enum names stored in settings, and reflection by name keep working.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# The app itself: keep every class and member (reflection, enums persisted by name, JSON by field).
-keep class com.ctodrs.saqrcode.** { *; }

# JGit: ServiceLoader, reflection and optional deps.
-dontwarn org.eclipse.jgit.**
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn javax.management.**
-dontwarn org.ietf.jgss.**
-dontwarn com.jcraft.jsch.**
-dontwarn org.bouncycastle.**
-dontwarn org.apache.sshd.**
-keep class org.eclipse.jgit.** { *; }
-keep class org.slf4j.** { *; }

# Shizuku: ShizukuStatus calls the private Shizuku.newProcess by reflection; the provider is in the manifest.
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.**

# Termux terminal emulator (JNI).
-keep class com.termux.terminal.** { *; }
-keepclasseswithmembernames class * { native <methods>; }

# OkHttp / Okio optional platforms.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
