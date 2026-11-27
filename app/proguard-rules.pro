# CineTrack ProGuard rules
-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep,includedescriptorclasses class io.github.cinetrack.data.**$$serializer { *; }
-keep,includedescriptorclasses class io.github.cinetrack.ui.navigation.**$$serializer { *; }
-keepclassmembers class io.github.cinetrack.data.** {
    *** Companion;
}
-keepclassmembers class io.github.cinetrack.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.cinetrack.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class io.github.cinetrack.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}
