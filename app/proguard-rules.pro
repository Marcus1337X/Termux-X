# Keep rules for Termux-X (R8 full release optimization)

# 1. Preserve all JNI native methods and Termux PTY bridge classes
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-keep class com.termux.terminal.JNI { *; }
-keep class com.termux.terminal.TerminalSession {
    public <methods>;
    protected <methods>;
}
-keep class com.termux.view.TerminalView {
    public <init>(android.content.Context, android.util.AttributeSet);
    public <methods>;
}

# 2. Preserve WebView @JavascriptInterface bridge (Editor HTML/JS Console)
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# 3. Preserve Kotlin metadata / coroutines / Compose stability essentials
-keepattributes Signature,InnerClasses,EnclosingMethod,LineNumberTable,SourceFile
-dontwarn com.termux.shared.**
-dontwarn com.google.common.**
-dontwarn org.lsposed.hiddenapibypass.**
