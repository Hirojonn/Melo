# Melo release rules. Media3/Coil ship their own consumer rules; these cover
# the app entry points R8 must not strip or rename.

# Manifest-declared playback service (instantiated by the system / MediaSession).
-keep class com.hiro.melomelo.PlaybackService { *; }
-keep class androidx.media3.session.MediaSessionService { *; }

# Media3 session IPC entry points.
-keep class androidx.media3.session.** { *; }
-dontwarn androidx.media3.**

# Coil image loading (reflection-free, but keep warnings quiet for its stubs).
-dontwarn coil.**

# NewPipeExtractor (YouTube extraction failsafe; service list is reflective).
-keep class org.schabi.newpipe.extractor.** { *; }
-dontwarn org.schabi.newpipe.**

# NewPipeExtractor bundles Rhino (org.mozilla.javascript) for JS deciphering;
# its JavaBeans/script-engine glue is desktop-only and absent on Android.
-dontwarn java.beans.**
-dontwarn javax.script.**
-dontwarn org.mozilla.javascript.**

# Helpful stack traces in release crash reports.
-keepattributes LineNumberTable,SourceFile
