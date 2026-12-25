package io.github.gcbond.openhc.security

/**
 * 安装包自检的本地实现，实现在 `libhwguard.so`（app/src/main/cpp/hwguard.c）。
 *
 * 发布证书摘要、正式包名都放在库里，并按密钥混淆存放；库中也没有 `Java_` 开头的入口符号，
 * 入口由 `JNI_OnLoad` 动态注册，反编译 Java 层看不到判定用的常量。
 *
 * 库不存在时（例如 x86 模拟器没有对应 ABI）[available] 为 false，由 [Guard] 退回纯 Kotlin 判定，
 * 界面功能不受影响。
 */
internal object NativeGuard {

    /** 加载成功。加载失败只会少一层校验，不应该让应用起不来。 */
    val available: Boolean = runCatching { System.loadLibrary("hwguard") }.isSuccess

    /**
     * 返回位掩码：1 证书摘要一致、2 包名一致、4 进程正被跟踪。
     *
     * 方法名是短名，与 C 侧注册表一致，别改。
     */
    external fun a(der: ByteArray, packageName: String): Int

    const val CERT_OK = 1
    const val PACKAGE_OK = 2
    const val TRACED = 4
}
