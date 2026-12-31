# Keep line numbers for readable crash traces.
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# Keep all Firestore / data model classes used with reflection (toObject / set).
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** { *; }

# Keep Google / Firebase / WebRTC JNI classes and native callbacks.
-keep class org.webrtc.** { *; }
-keep class io.getstream.webrtc.** { *; }
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-dontwarn org.webrtc.**
-dontwarn io.getstream.webrtc.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
