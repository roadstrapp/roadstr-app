# ── Roadstr ProGuard / R8 rules ───────────────────────────────────────────────

# Flutter engine — keep all reflection-based classes.
#
# Everything EXCEPT the Play Store deferred-component manager. Roadstr has no
# deferred components, so that class is never reached — but a blanket keep of
# io.flutter.** told R8 to preserve it anyway, and it carries references to
# com.google.android.play.core.*. Those references end up in the dex without
# the library behind them: dead symbols that would throw if anything ever
# reached them, and that F-Droid's scanner reports as Google dependencies.
# Excluding it lets R8 drop the class and the references with it.
# FlutterPlayStoreSplitApplication is excluded on the same grounds: it is the
# Application class for Play Store split installs, and this APK declares plain
# android.app.Application (verified with `aapt dump xmltree`), so nothing can
# reach it either. Both exclusions stay even though the Gradle build now
# refuses the com.google.android.play group outright — R8 keeping a class it
# cannot resolve is how the dangling references got into the dex in the first
# place.
-keep class !io.flutter.embedding.engine.deferredcomponents.**,!io.flutter.embedding.android.FlutterPlayStoreSplitApplication,io.flutter.** { *; }
-dontwarn io.flutter.**
-dontwarn com.google.android.play.core.**

# Kotlin coroutines & serialization
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# The plugin the reader of the old app's data uses for the encrypted store
-keep class com.it_nomads.fluttersecurestorage.** { *; }

# ── ONNX Runtime ─────────────────────────────────────────────────────────────
# R8 full-mode strips JNI-bound classes by default. The Java API (ai.onnxruntime.*)
# is called back from libonnxruntime.so and must be kept, or createSession()
# crashes in release builds.
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# Keep all classes that are serialised/deserialised from/to JSON
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses
