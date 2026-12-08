# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.bilanciafit.** { *** Companion; }
-keepclasseswithmembers class com.bilanciafit.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.bilanciafit.**$$serializer { *; }
