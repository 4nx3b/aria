-keep class com.music.innertube.** { *; }
-keep class com.metrolist.innertubex.** { *; }
-keep class org.schabi.newpipe.** { *; }
-keep class com.aria.music.youtube.** { *; }
-keep class com.aria.music.models.** { *; }
-keep class com.aria.music.nativecore.** { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, AnnotationDefault

# Optional transitive jsoup regex backend (not used on Android)
-dontwarn com.google.re2j.**
-dontwarn org.jsoup.**
-dontwarn org.mozilla.javascript.**
-dontwarn javax.naming.**
-dontwarn org.slf4j.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn kotlin.Metadata
-dontwarn io.ktor.**
-dontwarn kotlinx.serialization.**

# Preserve kotlinx.serialization serializers & companion objects
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.aria.music.**$$serializer { *; }
-keep,includedescriptorclasses class com.music.innertube.**$$serializer { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keepclassmembers class * {
    *** Companion;
}

# Preserve WebView JavascriptInterface methods used by Mochy's PoToken & Cipher engines
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Preserve enum values()/valueOf() for DataStore toEnum()/enumValueOf under R8 full mode
-keepclassmembers enum com.aria.music.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
