# kotlinx.serialization: conservar los serializadores generados de los DTO
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.vendofacil.app.data.remote.** { *** Companion; }
-keepclasseswithmembers class com.vendofacil.app.data.remote.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.vendofacil.app.data.remote.**$$serializer { *; }
