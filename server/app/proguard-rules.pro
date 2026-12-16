# Ktor ProGuard rules
-keep class io.ktor.** { *; }

# Kotlinx Serialization ProGuard rules
-keep class kotlinx.serialization.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class com.example.pocketcloud.**$serializer { *; }
-keepclassmembers class com.example.pocketcloud.** { *** Companion; }
-keep @kotlinx.serialization.Serializable class * { *; }

# BCrypt ProGuard rules
-keep class at.favre.lib.** { *; }

# Netty optional dependencies - not available on Android
-dontwarn org.apache.logging.log4j.**
-dontwarn org.apache.log4j.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.eclipse.jetty.npn.**
-dontwarn reactor.blockhound.**
-dontwarn io.netty.handler.ssl.BouncyCastle**
-dontwarn io.netty.handler.ssl.Conscrypt**
-dontwarn io.netty.handler.ssl.JettyNpn**
-dontwarn io.netty.util.internal.Hidden**
-dontwarn io.netty.internal.tcnative.**
-dontwarn com.sun.nio.file.SensitivityWatchEventModifier
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean
-dontwarn io.ktor.util.debug.**
