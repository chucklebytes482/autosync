# Application ID: runee.fun.autosync | Namespace: runee.fun.autosync
# Pertahankan model data, entitas Room, dan DTO agar R8 tidak menghapus field penting
-keep class runee.fun.autosync.data.db.** { *; }
-keep class runee.fun.autosync.drive.** { *; }
-keep class runee.fun.autosync.github.** { *; }
-keep class runee.fun.autosync.sync.** { *; }

# Room & WorkManager
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# OkHttp & Kotlin Coroutines
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.**
-dontwarn javax.annotation.**
