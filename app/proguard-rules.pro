# SQLCipher (JNI)
-keep class net.zetetic.** { *; }
-keepclassmembers class net.zetetic.** { *; }

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class com.sano.fasting.**$$serializer { *; }
-keepclassmembers class com.sano.fasting.** {
    *** Companion;
}
-keepclasseswithmembers class com.sano.fasting.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Glance callbacks are instantiated reflectively
-keep class * extends androidx.glance.appwidget.action.ActionCallback { <init>(); }

# PDFBox finds fonts, filters and security handlers by class name
-keep class com.tom_roush.** { *; }
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
