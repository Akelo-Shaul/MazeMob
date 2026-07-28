# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Keep line numbers so Play Console can deobfuscate crash stack traces
# (the mapping file is bundled into the .aab automatically by AGP).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Leaderboard models. Field access goes through explicit string keys today, but
# keep the names so a future switch to DocumentSnapshot.toObject() (which maps
# fields by reflection) doesn't silently start returning empty rows.
-keep class com.shaulakelo.mazemob.leaderboard.DailyEntry { *; }
-keep class com.shaulakelo.mazemob.leaderboard.AdventureEntry { *; }