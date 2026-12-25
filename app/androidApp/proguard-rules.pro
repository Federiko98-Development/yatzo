# Credential Manager loads its Play Services provider by reflection.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
# Optional SLF4J binding referenced by Ktor.
-dontwarn org.slf4j.impl.StaticLoggerBinder
# The QR scanner creates these by reflection; its own rule does not keep the constructor.
-keepclassmembers class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
