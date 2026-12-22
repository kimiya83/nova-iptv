# libVLC is called from native code by name.
-keep class org.videolan.** { *; }
# Keep class names readable in the on-screen crash report.
-dontobfuscate
