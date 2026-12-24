# System-bound services must keep their names for the manifest.
-keep class * extends android.service.notification.NotificationListenerService
-keep class * extends android.accessibilityservice.AccessibilityService
-keep class * extends android.app.Service
-keepattributes *Annotation*, InnerClasses
-dontwarn org.slf4j.**
