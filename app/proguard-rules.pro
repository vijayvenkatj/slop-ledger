# Paper Ledger — R8 rules (release build).
# Most rules ship with the libraries (Compose, Room, Navigation, DataStore).
# These keep kotlinx.serialization's generated serializers for the JSON export intact.

-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

# Keep the generated serializers and their companions for our @Serializable models.
-keep,includedescriptorclasses class com.paperledger.**$$serializer { *; }
-keepclassmembers class com.paperledger.** {
    *** Companion;
}
-keepclasseswithmembers class com.paperledger.** {
    kotlinx.serialization.KSerializer serializer(...);
}
