# Keep Retrofit & kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.greenloop.data.model.**$$serializer { *; }
-keepclassmembers class com.greenloop.data.model.** { *** Companion; }
