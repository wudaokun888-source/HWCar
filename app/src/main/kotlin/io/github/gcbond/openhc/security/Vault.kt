package io.github.gcbond.openhc.security

/**
 * 常量仓：作者信息、项目地址、发布证书指纹等不再以明文出现在源码与安装包里，
 * 统一以密文（异或后 Base64）形式存放，运行时解密。
 *
 * 这样做不是为了"加密"成不可破解——本地一定能解——而是让直接反编译拿字符串、
 * 换个包名重新签名再发布的人拿不到现成的明文信息，也拿不到可以直接比对的证书指纹。
 */
internal object Vault {

    /** 与 [text] 配合的异或密钥；分开放，避免和密文出现在同一段连续字节里。 */
    private val key = intArrayOf(
        0x37, 0x61, 0x4D, 0x1B, 0x59, 0x0C, 0x7E, 0x23, 0x6A, 0x15, 0x72, 0x48,
    )

    /** 作者 */
    const val AUTHOR = "0ubi8+amm5Pl8/nB0uTG"

    /** 抖音号 */
    const val DOUYIN = "dAApcjVgH0BEVh49VQ=="

    /** 本项目地址 */
    const val REPO = "XxU5ayo2UQwNfAYgQgNjeDZhUVQfcRMnXBQjI2E0U1AFYAArUk4FTBptDA=="

    /** 上游原项目地址 */
    const val UPSTREAM = "XxU5ayo2UQwNfAYgQgNjeDZhUWQtVx0mUy0seXZDDkYEXTE="

    /** 本应用发布证书的 SHA-256（小写十六进制），用来判断安装包是不是官方构建。 */
    const val CERT_SHA256 = "B1UpfWg7S0JeIUssBVApL2s+TUcLdkVxDlh7fW9oTRFfdBQsAAUsLG5uRkJZLEd5AgQvImhqThRYLRZ8AwB4KA=="

    /** 正式包名 */
    const val PACKAGE = "VA4gNTF7HUIYOx4hWQo="

    /** 解密密文。传入非密文或解码失败时返回空串，调用方按"取不到"处理。 */
    fun text(blob: String): String = runCatching {
        val raw = android.util.Base64.decode(blob, android.util.Base64.DEFAULT)
        val out = ByteArray(raw.size)
        for (i in raw.indices) out[i] = (raw[i].toInt() xor key[i % key.size]).toByte()
        String(out, Charsets.UTF_8)
    }.getOrDefault("")
}
