# Preserve line numbers for stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization runtime & generated serializers
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep NotifyBridge @Serializable models and their generated serializers
-keep @kotlinx.serialization.Serializable class com.notifybridge.app.core.model.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.notifybridge.app.core.model.** {
    static ** Companion;
    kotlinx.serialization.KSerializer serializer(...);
    <init>(...);
}
-keep class com.notifybridge.app.core.model.**$$serializer { *; }

# Generic rule for any @Serializable class in app
-keep,includedescriptorclasses class com.notifybridge.app.**$$serializer { *; }
-keepclassmembers class com.notifybridge.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.notifybridge.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp & Okio optional platform dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.slf4j.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase
