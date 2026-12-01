# NetGozar Android — ProGuard

# هستهٔ Xray با بازتاب بارگذاری می‌شود؛ نام کلاس‌هایش باید بماند
-keep class libXray.** { *; }
-keep class com.xray.** { *; }
-keep class go.** { *; }
-dontwarn libXray.**
-dontwarn go.**

# نگه‌داشتن نام کلاس‌های مدل برای خواندن JSON
-keepclassmembers class top.netgozar.app.core.** { *; }
-keep class top.netgozar.app.vpn.** { *; }

# Coroutines
-dontwarn kotlinx.coroutines.**

# Compose
-dontwarn androidx.compose.**

# اسکنر QR
-keep class com.journeyapps.barcodescanner.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
