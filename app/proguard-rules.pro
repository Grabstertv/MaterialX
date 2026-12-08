# MaterialX R8 rules.
# kotlinx.serialization: keep generated serializers.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.grabsterstudios.materialx.** { *** Companion; }
-keepclasseswithmembers class com.grabsterstudios.materialx.** { kotlinx.serialization.KSerializer serializer(...); }
# jsoup / okhttp optional deps
-dontwarn org.jspecify.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.google.re2j.**
# WebView bridges: names are part of the page contract (MXChrome.dialog).
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
