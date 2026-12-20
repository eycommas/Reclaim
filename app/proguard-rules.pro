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

# Shizuku
-keep class rikka.shizuku.** { *; }
-keepclassmembers class * {
    @rikka.shizuku.** <methods>;
}
# --- Reclaim -------------------------------------------------------------------------------------
# Shrink and optimize, but keep every name: settings, enum values and component names are stored
# and looked up by name (DataStore enums, the accessibility component, settings files).
-dontobfuscate
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
# libsu's root shell is created reflectively
-keep class com.topjohnwu.superuser.** { *; }
-dontwarn com.topjohnwu.superuser.**
# Tink (through androidx.security-crypto) refers to compile-only annotations
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
