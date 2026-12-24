# Keep Room database, entities, and type converters
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep class com.prefixguard.app.data.db.DbTypeConverters { *; }

# Keep enums accessed via valueOf() / name for Room, DataStore, and JSON backup
-keepclassmembers enum com.prefixguard.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Android Telecom / Application entry points
-keep class com.prefixguard.app.PrefixGuardApp { *; }
-keep class com.prefixguard.app.service.PrefixCallScreeningService { *; }

-dontwarn androidx.room.paging.**
