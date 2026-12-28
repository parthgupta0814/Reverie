# Keep rules for Reverie release builds (com.parth.reverie).

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.parth.reverie.**$$serializer { *; }
-keepclassmembers class com.parth.reverie.** { *** Companion; }

# Room entities and database
-keep class com.parth.reverie.core.database.entity.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Hilt & Dagger
-dontwarn dagger.hilt.**

# Credential Manager & Google Identity
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Firebase Auth, Firestore, Storage & gRPC
-keepattributes Signature, RuntimeVisibleAnnotations, AnnotationDefault
-dontwarn io.grpc.**
-dontwarn com.google.firebase.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
