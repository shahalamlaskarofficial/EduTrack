# Keep Kotlinx Serialization metadata and generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.edutrack.app.data.syllabus.**$$serializer { *; }
-keepclassmembers class com.edutrack.app.data.syllabus.** {
    *** Companion;
}
-keepclasseswithmembers class com.edutrack.app.data.syllabus.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.edutrack.app.data.backup.**$$serializer { *; }
-keepclassmembers class com.edutrack.app.data.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.edutrack.app.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room database, entities, DAOs and TypeConverters
-keep class com.edutrack.app.data.local.** { *; }

# Keep WorkManager worker constructors
-keep class com.edutrack.app.notifications.StudyReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep enum valueOf / values for Room and Backup parsing
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Strip verbose and debug logs in Release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
