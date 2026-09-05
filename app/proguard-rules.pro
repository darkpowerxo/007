# The watch face, its editor and the complication data source are all entered by the
# system through the manifest, so keep them and anything the watch face framework reflects on.
-keep class com.tacticalcompass.watchface.CompassWatchFaceService { *; }
-keep class com.tacticalcompass.watchface.complication.** { *; }
-keep class com.tacticalcompass.watchface.editor.** { *; }
-keep class androidx.wear.watchface.** { *; }
-dontwarn androidx.wear.watchface.**
