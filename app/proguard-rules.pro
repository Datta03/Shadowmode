# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Firebase
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**

# Firestore model classes — keep all fields for reflection-based deserialization
-keep class com.shadowmode.app.model.** { *; }
-keepclassmembers class com.shadowmode.app.model.** { *; }

# ViewBinding
-keep class com.shadowmode.app.databinding.** { *; }

# General Android
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn javax.annotation.**
