# Keep kotlinx.serialization serializers & companions
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.ironset.app.data.backup.**$$serializer { *; }
-keepclassmembers class com.ironset.app.data.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.ironset.app.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ironset.app.data.cloud.**$$serializer { *; }
-keepclassmembers class com.ironset.app.data.cloud.** {
    *** Companion;
}
-keepclasseswithmembers class com.ironset.app.data.cloud.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room entities, DAOs, and generated database impls
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.ironset.app.data.local.entity.** { *; }
-keep class com.ironset.app.data.local.IronSetDatabase_Impl { *; }

# Keep Android manifest components
-keep public class com.ironset.app.IronSetApplication
-keep public class com.ironset.app.MainActivity
-keep public class com.ironset.app.system.**
-keep public class com.ironset.app.widget.**
