# Keep Room entities & WorkManager workers intact if referenced by reflection
-keep class * extends androidx.room.RoomDatabase
-keep class com.rev.onenumber.data.** { *; }
-keep class com.rev.onenumber.reminder.** { *; }
