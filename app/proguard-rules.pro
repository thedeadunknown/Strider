-dontobfuscate
-keepattributes *Annotation*

# Keep WebView JS interface if added later
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Brave adblock-rust JNI wrapper classes and native entry points
-keep class org.mlm.adblock.** { *; }
-keepclassmembers class org.mlm.adblock.** {
    native <methods>;
}
