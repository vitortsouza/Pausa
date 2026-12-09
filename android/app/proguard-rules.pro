# Pausa ProGuard rules
# Keep Hilt-generated classes
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.lifecycle.DefaultViewModelFactories$Factory { *; }
# Keep Room entities and DAOs
-keep class com.pausa.app.data.** { *; }
# Keep BroadcastReceiver entry points
-keep class com.pausa.app.platform.** { *; }