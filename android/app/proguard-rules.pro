# Keep Moshi-reflective classes (we use kotlin reflection adapter for now)
-keep class kotlin.reflect.jvm.internal.** { *; }
-keepclassmembers class ** {
    @com.squareup.moshi.JsonClass <methods>;
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}

# Room
-keep class androidx.room.** { *; }
