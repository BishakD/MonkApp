# Preserve generic signatures, annotations, and enclosing info for Gson TypeToken & Room
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*

# Keep ONLY Gson-serialized DTOs so R8 can shrink/obfuscate SupabaseFriendsClient,
# AuthSecureStore, FriendsSyncManager, and other data internals.
-keep class com.brainguard.app.data.FriendProfile { *; }
-keep class com.brainguard.app.data.FriendshipRow { *; }
-keep class com.brainguard.app.data.FriendDailyStat { *; }
-keep class com.brainguard.app.data.AuthSession { *; }
-keep class com.brainguard.app.data.FriendsDashboard { *; }
-keep class com.brainguard.app.data.FriendCardData { *; }
-keep class com.brainguard.app.data.PendingRequestData { *; }
-keep enum com.brainguard.app.data.BattleOutcome { *; }

# Keep Gson-serialized Pomodoro & Ambient DTOs (no @SerializedName; field names match JSON)
-keep class com.brainguard.app.pomodoro.AmbientStarterMix { *; }
-keep class com.brainguard.app.pomodoro.FocusTodoItem { *; }
-keep class com.brainguard.app.pomodoro.PomodoroPreset { *; }
-keep class com.brainguard.app.pomodoro.PomodoroActiveState { *; }
-keep class com.brainguard.app.pomodoro.PomodoroStatus { *; }
-keep class com.brainguard.app.pomodoro.PomodoroPhase { *; }

# Keep Gson reflection helpers and @SerializedName fields
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Keep enum lookup helpers used by serialization and valueOf()
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve enum constant fields under R8 full mode for Gson serialization
-keepclassmembers enum com.brainguard.app.** {
    <fields>;
}

# Keep Android entry points referenced by manifest, system binds, or class.java.name
-keep class com.brainguard.app.service.BrainGuardAccessibilityService { *; }
-keep class com.brainguard.app.service.MonkDeviceAdminReceiver { *; }
-keep class com.brainguard.app.service.BootReceiver { *; }
-keep class com.brainguard.app.service.AmbientPlaybackService { *; }
-keep class com.brainguard.app.service.PomodoroTimerService { *; }
-keep class com.brainguard.app.widget.** { *; }

# Optional OkHttp / TLS / annotation references not shipped on Android
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn sun.misc.Unsafe

