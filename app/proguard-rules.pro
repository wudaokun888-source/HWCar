# HWCar 发布包混淆规则
# 目标：自有代码全部改名（类名、方法名、字段名），字符串常量里的作者/地址/证书信息另外走密文，
# 反编译出来看到的是一堆 a/b/c，而不是能直接照着抄的结构。

# ── 保留 Android 组件与反射入口 ────────────────────────────────
# 清单里声明的组件由系统按名字实例化，R8 已按清单自动保留，这里补上被反射调用的字段。
-keepattributes InnerClasses,Signature,EnclosingMethod

# SystemProperties 反射只调系统类的方法，系统类不会被混淆，无需额外规则。

# kotlinx.serialization 的 JsonObject 走的是库内序列化器，保留其元数据。
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ── 三方库 ────────────────────────────────────────────────────
# BouncyCastle（core:auth 里做加密）大量依赖按名字取 provider。
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
-dontwarn org.slf4j.**
-dontwarn org.apache.harmony.**

# zxing 生成配对二维码按名字查编码器。
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# ── 自有代码 ──────────────────────────────────────────────────
# 安装包自检的入口保留名字，方便后续版本热修时定位；其余全部混淆。
-keep class io.github.gcbond.openhc.security.Guard { public *; }

# 本地校验库的 JNI 入口：JNI_OnLoad 按类名找 NativeGuard、按注册表调方法 a，
# 类名和方法名一旦被改，库就注册不上（表现为校验永久不可用），所以整类保留。
-keep class io.github.gcbond.openhc.security.NativeGuard { *; }
-keepclasseswithmembernames class io.github.gcbond.openhc.security.NativeGuard {
    native <methods>;
}

# 数据类保留字段名（反射与日志排查用），方法体照样混淆。
-keepclassmembers class io.github.gcbond.openhc.** {
    <fields>;
}

# ── 精简 ──────────────────────────────────────────────────────
# 发布包不打日志，减小体积也少暴露内部状态。
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# 去掉调试信息里的行号以外的冗余内容
-keepattributes SourceFile
-renamesourcefileattribute SourceFile
