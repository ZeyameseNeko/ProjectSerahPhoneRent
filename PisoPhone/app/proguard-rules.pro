# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
