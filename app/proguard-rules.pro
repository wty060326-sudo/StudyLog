# Keep Kotlin Serialization models for JSON backup/restore
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.studylog.app.domain.backup.**$$serializer { *; }
-keepclassmembers class com.studylog.app.domain.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.studylog.app.domain.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
