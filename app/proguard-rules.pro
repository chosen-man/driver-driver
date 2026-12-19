# WorkManager persists fully qualified worker names in its database across upgrades.
-keep class com.ubercharged.driverdriver.** extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
