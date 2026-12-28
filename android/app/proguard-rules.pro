# 앱 화면(WebView)이 이름으로 부르는 함수는 이름을 바꾸거나 지우지 않아요
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*, JavascriptInterface, Signature, InnerClasses
