# Keep RootEncoder streaming classes and JNI callbacks
-keep class com.pedro.** { *; }
-dontwarn com.pedro.**

# Keep Ramji Live App models and service entry points
-keep class com.ramjilive.app.streaming.** { *; }
-keep class com.ramjilive.app.data.** { *; }
