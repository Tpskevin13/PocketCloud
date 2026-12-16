# ProGuard rules for PocketCloud Client
-keep class io.ktor.** { *; }
-keep class kotlinx.serialization.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class com.pocketcloud.client.**$serializer { *; }
-keepclassmembers class com.pocketcloud.client.** { *** Companion; }
-keep @kotlinx.serialization.Serializable class * { *; }
-keep class coil.** { *; }

# Missing classes - not available on Android
-dontwarn com.google.errorprone.annotations.**
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean
-dontwarn io.ktor.util.debug.**
