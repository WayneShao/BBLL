# Keep PICO Space Pro presentation runtime entry points for release verification
# and reflective/SDK callbacks.
-keep class com.xx.blbl.pico.PicoRuntime { *; }
-keep class com.xx.blbl.pico.PicoFollowBridge { *; }
-keep class com.xx.blbl.pico.PicoFollowStageKt { *; }
-keep class com.xx.blbl.pico.PicoSettings { *; }
-keep class com.xx.blbl.pico.PicoPreferences { *; }
-keep interface com.xx.blbl.pico.PicoFollowHost { *; }
