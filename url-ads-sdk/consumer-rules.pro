# Minimal R8 Full Mode compatible consumer rules for frogo-url-ads-android.
# Keep only components instantiated reflectively by the Android framework.
-keep class com.frogobox.urlads.internal.ui.UrlInterstitialActivity {
    public <init>();
}
