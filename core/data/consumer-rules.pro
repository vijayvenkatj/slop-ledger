-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.paperledger.**$$serializer { *; }
-keepclassmembers class com.paperledger.** {
    *** Companion;
}
-keepclasseswithmembers class com.paperledger.** {
    kotlinx.serialization.KSerializer serializer(...);
}
