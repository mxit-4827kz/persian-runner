# Keep JavaScript interface methods callable from WebView
-keepclassmembers class com.persianrunner.MainActivity$AndroidBridge {
    @android.webkit.JavascriptInterface <methods>;
}
