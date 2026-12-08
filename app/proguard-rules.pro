# MaterialX R8 rules.
# kotlinx.serialization: keep generated serializers.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.orangehubx.materialx.** { *** Companion; }
-keepclasseswithmembers class com.orangehubx.materialx.** { kotlinx.serialization.KSerializer serializer(...); }
# jsoup / okhttp optional deps
-dontwarn org.jspecify.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.google.re2j.**
