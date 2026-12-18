# Keep readable crash stack traces in release builds.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve JNI bridge class and all native entry points called from libopenchart_android.so.
-keep class app.openchart.android.data.RustBridge {
    native <methods>;
}
-keepclasseswithmembernames class * {
    native <methods>;
}

# Preserve kotlinx.serialization metadata/serializers for Navigation 3 NavKey routes.
-keepattributes *Annotation*,InnerClasses,Signature
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class app.openchart.android.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keep class <1>$$serializer { *; }

# Keep @Keep-annotated APIs if added later.
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <methods>;
    @androidx.annotation.Keep <fields>;
}

