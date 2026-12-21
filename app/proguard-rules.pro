# StyleoAI ProGuard / R8 Rules (com.styleoai.app)
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve StyleoAI models and Room entities
-keep class com.styleoai.app.model.** { *; }
-keep class com.styleoai.app.data.local.**Entity { *; }
-keep class com.styleoai.app.data.remote.** { *; }

# Retrofit 2 & OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Moshi Codegen
-keep class kotlin.Metadata { *; }
-keepclasseswithmembers class * {
    @com.squareup.moshi.JsonClass *;
}
-keep class * extends com.squareup.moshi.JsonAdapter { *; }

# Firebase & Google Play Services
-keepattributes EnclosingMethod, Signature
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# Razorpay (when SDK dependency is added for approved India UCB / non-Play builds)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface
-dontwarn com.razorpay.**
-keep class com.razorpay.** { *; }
