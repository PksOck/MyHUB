# Keep kotlinx.serialization generated serializers and models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class si.jan.apphub.model.**$$serializer { *; }
-keepclassmembers class si.jan.apphub.model.** {
    *** Companion;
}
-keepclasseswithmembers class si.jan.apphub.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class si.jan.apphub.network.**$$serializer { *; }
-keepclassmembers class si.jan.apphub.network.** {
    *** Companion;
}
-keepclasseswithmembers class si.jan.apphub.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}
