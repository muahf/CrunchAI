-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Модели и DTO, которые читает kotlinx.serialization / Retrofit.
-keep class com.example.crunchai.domain.model.** { *; }
-keep class com.crunchai.data.remote.dto.** { *; }
-keep class com.crunchai.data.remote.network.ErrorEnvelopeDto { *; }
-keep class com.crunchai.data.remote.network.ErrorBodyDto { *; }

-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-keepclasseswithmembers class **$$serializer { *; }
-keepclassmembers class * {
    *** Companion;
}

# Retrofit suspend-вызовы.
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# Room и Hilt подтягивают свои consumer-rules; модели таблиц не выкидываем.
-keep @androidx.room.Entity class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
