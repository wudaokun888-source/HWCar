package io.github.gcbond.openhc.mirror

import java.io.DataInputStream
import java.io.DataOutputStream

/**
 * 手机投屏的自有协议（只在 HWCar 自己的两端之间用，不跟任何标准对齐）。
 *
 * 一条 TCP 连接上：
 * ```
 * 8 字节魔数 "HWC MIR1\0"  +  int 宽 + int 高 + int 帧率
 * 之后循环：int 长度 + 这么长的 Annex-B 数据（H.264 访问单元，关键帧前带 SPS/PPS）
 * ```
 * 参数集带在码流里（不走单独通道），车机这边的解码器本来就是按「关键帧前的 SPS/PPS」配的，
 * 断线重连只要等下一个关键帧就能接上。
 */
internal object MirrorProtocol {

    const val PORT = 8787

    /** 认版本的魔数；对不上说明连到的不是 HWCar 的投屏口。 */
    private val MAGIC = byteArrayOf(0x48, 0x57, 0x43, 0x4D, 0x49, 0x52, 0x31, 0x00)

    /** 一帧的长度上限，防止对端发错长度把内存吃光（4K 的关键帧也就几 MB）。 */
    private const val MAX_FRAME = 16 * 1024 * 1024

    data class Header(val width: Int, val height: Int, val fps: Int)

    fun writeHeader(out: DataOutputStream, header: Header) {
        out.write(MAGIC)
        out.writeInt(header.width)
        out.writeInt(header.height)
        out.writeInt(header.fps)
        out.flush()
    }

    /** 读握手头；魔数不对、尺寸离谱都直接报错，由调用方断线。 */
    fun readHeader(input: DataInputStream): Header {
        val magic = ByteArray(MAGIC.size)
        input.readFully(magic)
        require(magic.contentEquals(MAGIC)) { "不是 HWCar 投屏连接" }
        val width = input.readInt()
        val height = input.readInt()
        val fps = input.readInt()
        require(width in 2..8192 && height in 2..8192) { "画面尺寸不对：${width}x$height" }
        return Header(width, height, fps.coerceIn(1, 120))
    }

    /** 读一帧；连接到头了返回 null。 */
    fun readFrame(input: DataInputStream): ByteArray? {
        val length = try {
            input.readInt()
        } catch (e: java.io.EOFException) {
            return null
        }
        require(length in 1..MAX_FRAME) { "帧长度不对：$length" }
        val data = ByteArray(length)
        input.readFully(data)
        return data
    }

    fun writeFrame(out: DataOutputStream, data: ByteArray, offset: Int, length: Int) {
        out.writeInt(length)
        out.write(data, offset, length)
        out.flush()
    }
}
