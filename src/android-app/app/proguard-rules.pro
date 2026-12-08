# Retrofit / OkHttp keep rules
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.hustomorrow.app.data.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
