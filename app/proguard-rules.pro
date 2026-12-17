# Keep JavaScriptInterface annotations & bridged methods for WebView
-keepattributes JavascriptInterface
-keepattributes *Annotation*

-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep MainActivity JS bridge classes intact in Release AAB builds
-keep class com.kumara.cvmaker.MainActivity$AdMobBridge { *; }
-keep class com.kumara.cvmaker.MainActivity$PrintBridge { *; }
-keep class com.kumara.cvmaker.MainActivity$ThemeBridge { *; }

# Keep WebView client callbacks intact
-keepclassmembers class * extends android.webkit.WebViewClient {
    public *;
}
-keepclassmembers class * extends android.webkit.WebChromeClient {
    public *;
}

# Preserve readable line numbers for Play Console crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
