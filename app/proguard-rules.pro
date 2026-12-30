# The source is open, and readable names make reports of crashes useful.
-dontobfuscate

# The validator of Google and what it reads packages with look up classes by their names.
-keep class com.google.android.wearable.watchface.** { *; }
-keep class com.android.apksig.** { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn **
