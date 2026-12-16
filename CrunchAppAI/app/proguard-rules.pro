-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Сохраняем классы навигации (Jetpack Compose Navigation с kotlinx.serialization)
-keep class com.crunchai.presentation.navigation.** { *; }
-keep class com.example.crunchai.domain.model.** { *; }
-keep class com.crunchai.data.remote.dto.** { *; }
-keep class com.crunchai.data.remote.network.** { *; }
-keep class com.crunchai.presentation.** { *; }

-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-keepclasseswithmembers class **$$serializer { *; }
-keepclassmembers class * {
    *** Companion;
}

# Retrofit, OkHttp и Kotlin Coroutines
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-dontwarn okhttp3.**
-dontwarn retrofit2.**
-dontwarn kotlinx.serialization.**

# Room, Hilt и DataStore
-keep @androidx.room.Entity class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep,allowshrinking,allowobfuscation @dagger.hilt.android.AndroidEntryPoint class *
-keep,allowshrinking,allowobfuscation @HiltViewModel class *

# TensorFlow Lite
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
