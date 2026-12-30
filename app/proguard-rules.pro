# The source is open, and readable names make reports of crashes useful.
-dontobfuscate

# Leaving out what nobody uses is what counts. Rewriting the rest saved little and broke a list of Compose.
-dontoptimize

# The validator of Google and what it reads packages with look up classes by their names.
-keep class com.google.android.wearable.watchface.** { *; }
-keep class com.android.apksig.** { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn **
