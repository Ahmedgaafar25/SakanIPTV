# WebView JavaScript bridge: methods are invoked reflectively from assets/app.js.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.sakan.iptv.MainActivity$Bridge { *; }
# App classes are small; keep names/signatures stable for reflection-free safety
# (Media3/AndroidX ship their own consumer rules).
-keep class com.sakan.iptv.** { *; }
