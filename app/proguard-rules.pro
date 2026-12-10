# ADB transport (dadb) uses java.security + okio; keep classes reachable reflectively.
-keep class dadb.** { *; }
-keep class okio.** { *; }
-dontwarn org.jetbrains.annotations.**
-dontwarn org.codehaus.mojo.**
