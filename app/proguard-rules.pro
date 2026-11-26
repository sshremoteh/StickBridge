# StickBridge ProGuard / R8 rules
-keep class com.stickbridge.converter.NativeMediaBridge { *; }
-keep class com.stickbridge.converter.NativeConversionResult { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keepclassmembers class com.stickbridge.telegram.model.** { *; }
