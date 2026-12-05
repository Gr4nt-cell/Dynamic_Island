-keep class com.gr4nt.island.service.** { *; }

# LSPosed entry point (named in assets/xposed_init) and the Xposed API it calls
-keep class com.gr4nt.island.xposed.** { *; }
-dontwarn de.robv.android.xposed.**
