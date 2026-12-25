package io.github.gcbond.openhc.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.util.Log
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 安装包自检：签名证书、包名、调试器。
 *
 * 判定看两个事实：
 *  - 这份 APK 的签名证书 SHA-256 是不是本项目发布证书（[Vault.CERT_SHA256]）；
 *  - 包名是不是正式包名（[Vault.PACKAGE]）。
 *
 * 同一个判断走两条路：Kotlin 侧自己算一遍，本地库 `libhwguard.so` 用混淆后的常量再算一遍，
 * 两边都通过才算官方构建。只想改一处代码绕过校验的话，改 Kotlin 还要改 so，改 so 还要对密文，
 * 成本比原来高得多。本地库加载失败时（少数没有对应 ABI 的设备）只按 Kotlin 侧判定，不影响使用。
 *
 * 结果只用于提示，不锁功能：用户拿同一把密钥自己重新编译不会误伤；
 * 换名字、换包名重签后传播的版本，启动、连接前、关于页都会标出来。
 */
object Guard {

    data class Audit(
        /** 签名与本项目发布证书一致，且包名未被改动。 */
        val official: Boolean,
        /** 当前进程是否挂着调试器。 */
        val debuggerAttached: Boolean,
        /** 实测到的签名证书 SHA-256，小写十六进制；取不到时为空串。 */
        val certificate: String,
        /** 一句话结论，直接给界面用。 */
        val verdict: String,
        /** 本地库给出的位掩码；库没加载时为 -1。 */
        val nativeBits: Int = -1,
    )

    @Volatile
    private var cached: Audit? = null

    private val _warnings = MutableStateFlow(0)

    /** 连接前复核没通过时自增，界面收到后把提示再弹一次。 */
    val warnings: StateFlow<Int> = _warnings.asStateFlow()

    fun audit(context: Context): Audit =
        cached ?: synchronized(this) {
            cached ?: evaluate(context).also { cached = it }
        }

    /**
     * 连接前的复核：丢掉缓存重新取签名、重新问本地库。
     * 不改连接流程，只在判定为非官方时发一次信号，由界面提示。
     */
    fun gateAtConnect(context: Context) {
        val fresh = synchronized(this) {
            cached = null
            evaluate(context)
        }
        cached = fresh
        if (!fresh.official) _warnings.value += 1
    }

    private fun evaluate(context: Context): Audit {
        val der = signerDer(context)
        val cert = der?.let { sha256(it) } ?: ""
        val expected = Vault.text(Vault.CERT_SHA256)
        val packageOk = context.packageName == Vault.text(Vault.PACKAGE)
        val certOk = expected.isNotEmpty() && cert.equals(expected, ignoreCase = true)
        val javaOk = certOk && packageOk

        val bits = if (NativeGuard.available && der != null) {
            runCatching { NativeGuard.a(der, context.packageName) }.getOrDefault(-1)
        } else {
            -1
        }
        val nativeOk = bits >= 0 &&
            (bits and NativeGuard.CERT_OK) != 0 &&
            (bits and NativeGuard.PACKAGE_OK) != 0

        // 本地库没加载时 bits 是 -1，-1 and TRACED 会恒为真，所以先确认位掩码有效再看这一位。
        val nativeTraced = bits >= 0 && (bits and NativeGuard.TRACED) != 0
        val attached = runCatching {
            Debug.isDebuggerConnected() || Debug.waitingForDebugger() || nativeTraced
        }.getOrDefault(false)

        val official = javaOk && (bits < 0 || nativeOk)
        val verdict = when {
            official -> "官方构建"
            !javaOk && bits >= 0 && nativeOk -> "签名不合，安装包被改动"
            !certOk -> "签名不符，疑似被二次打包"
            else -> "包名被改动"
        }
        return Audit(
            official = official,
            debuggerAttached = attached,
            certificate = cert,
            verdict = verdict,
            nativeBits = bits,
        ).also {
            runCatching {
                Log.i(
                    "HWGuard",
                    "audit official=$official certOk=$certOk packageOk=$packageOk " +
                        "javaOk=$javaOk lib=${NativeGuard.available} bits=$bits",
                )
            }
        }
    }

    /** 本地校验是否在用（关于页展示用）。 */
    fun nativeActive(): Boolean = NativeGuard.available

    /** 取当前 APK 签名证书的 DER 原文，取不到时为 null。 */
    private fun signerDer(context: Context): ByteArray? = runCatching {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
    }.getOrNull()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** 关于页展示用：证书指纹每 8 位断开，方便肉眼比对。 */
    fun readableCertificate(cert: String): String {
        if (cert.isEmpty()) return "未取到"
        return cert.chunked(8).take(8).joinToString(" ").uppercase()
    }
}
