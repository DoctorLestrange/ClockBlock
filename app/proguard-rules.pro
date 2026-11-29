# Preserve stack trace line numbers for crash diagnostics in production releases
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Room entities, DAOs, and Database implementations
-keep class com.example.data.db.** { *; }

# Keep Android entry points (Application, Activity, Foreground Service, Alarm Receiver)
-keep class com.example.ClockBlockApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.service.TimerForegroundService { *; }
-keep class com.example.service.TimerAlarmReceiver { *; }
