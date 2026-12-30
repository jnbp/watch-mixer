# The source is open, and readable names make reports of crashes useful.
-dontobfuscate

# Leaving out what nobody uses is what counts. Rewriting the rest saved little and broke a list of Compose.
-dontoptimize

# The validator of Google and the libraries it brings along find their classes by name. So everything
# stays that does not belong to the large libraries below.
-keep class !androidx.**, !kotlin.**, !kotlinx.**, !com.google.android.gms.**, !com.google.common.**, !com.google.mlkit.**, !com.google.firebase.**, !com.google.android.datatransport.**, ** { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn **
