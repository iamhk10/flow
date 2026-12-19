# Flow R8 rules. Room and Compose ship their own consumer rules.
-keep class com.x.myview.FlowApp { *; }
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.jspecify.**
# ViewModels are created reflectively by the default factory (MainViewModel(Application)).
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# QR scanning and drawing
-keep class com.google.mlkit.vision.codescanner.** { *; }
-dontwarn com.google.mlkit.**
