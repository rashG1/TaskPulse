# Add project specific ProGuard rules here.
# Minification is disabled for this project; rules kept for completeness.

-keepattributes *Annotation*

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**

# WorkManager workers are instantiated reflectively
-keep class * extends androidx.work.ListenableWorker { *; }
