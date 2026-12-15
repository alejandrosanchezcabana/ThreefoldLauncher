# Keep rules for the release build's R8 pass, on top of proguard-android-optimize.txt and the rules
# every library ships. Add a rule here only for something R8 can't see is used: reflection,
# or a class named only in a string. Manifest components and enums read with valueOf/name are
# already handled by R8.

# Keeps line numbers in release stack traces. The mapping that turns them back into names is in
# app/build/outputs/mapping/release/mapping.txt, and travels inside the App Bundle, so Play has it too.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
