package io.github.gcbond.openhc.mirror

import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.view.Surface
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * 手机侧的发送端：抓屏（VirtualDisplay）→ H.264 硬编 → 一条 TCP 发给车机。
 *
 * 编码参数按「车机上看得清、手机不发烫」取：短边缩到 1080 以内、30 帧、4.5 Mbps、每秒一个关键帧
 * （关键帧密一点，断线重连不用等太久）。码流里的参数集（SPS/PPS）在每个关键帧前重发一次，
 * 车机的解码器每次都能自己接上。
 *
 * 只做画面，不带声音、不收反向触摸——车机那边看到的是一面「只能看」的镜子。
 */
class MirrorSender(
    private val projection: MediaProjection,
    private val host: String,
    private val onState: (State) -> Unit,
) {

    sealed interface State {
        data object Connecting : State
        data class Streaming(val width: Int, val height: Int) : State
        data object Stopped : State
        data class Failed(val reason: String) : State
    }

    private val codecLock = Any()
    private var codec: MediaCodec? = null
    private var display: VirtualDisplay? = null
    private var socket: Socket? = null
    private var output: DataOutputStream? = null
    private var drainThread: Thread? = null
    private var csd: ByteArray? = null

    @Volatile
    private var stopped = false

    /** 开始投屏。阻塞到连上车机为止（在调用线程上做，调用方自己起线程）。 */
    fun start(width: Int, height: Int, densityDpi: Int, fps: Int) {
        try {
            onState(State.Connecting)
            val sock = Socket()
            sock.tcpNoDelay = true
            sock.connect(InetSocketAddress(host, MirrorProtocol.PORT), CONNECT_TIMEOUT_MS)
            socket = sock
            val out = DataOutputStream(BufferedOutputStream(sock.getOutputStream(), 256 * 1024))
            output = out
            MirrorProtocol.writeHeader(out, MirrorProtocol.Header(width, height, fps))

            val format = MediaFormat.createVideoFormat(MIME, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                // 有的机器要靠这个键才会把参数集跟在关键帧前面；自带的 csd 我们也手动补一份。
                setInteger("prepend-sps-pps-to-idr-frames", 1)
            }
            val encoder = MediaCodec.createEncoderByType(MIME)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val input = encoder.createInputSurface()
            encoder.start()
            synchronized(codecLock) { codec = encoder }

            display = projection.createVirtualDisplay(
                "HWCar-Mirror",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                input,
                null,
                null,
            )
            onState(State.Streaming(width, height))
            drain(encoder)
        } catch (e: Exception) {
            stop()
            onState(State.Failed(e.message ?: "投屏失败"))
        }
    }

    /** 停止抓屏、编码和连接。可以重复调用。 */
    fun stop() {
        stopped = true
        synchronized(codecLock) {
            codec?.let { runCatching { it.stop() }; runCatching { it.release() } }
            codec = null
        }
        display?.let { runCatching { it.release() } }
        display = null
        runCatching { output?.close() }
        output = null
        runCatching { socket?.close() }
        socket = null
        runCatching { projection.stop() }
        drainThread?.interrupt()
    }

    private fun drain(encoder: MediaCodec) {
        val bufferInfo = MediaCodec.BufferInfo()
        drainThread = Thread.currentThread()
        while (!stopped) {
            val index = try {
                encoder.dequeueOutputBuffer(bufferInfo, DEQUEUE_TIMEOUT_US)
            } catch (e: IllegalStateException) {
                break
            }
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                csd = readCsd(encoder.outputFormat)
                continue
            }
            if (index < 0) continue
            val buffer = encoder.getOutputBuffer(index)
            if (buffer == null) {
                encoder.releaseOutputBuffer(index, false)
                continue
            }
            try {
                if (bufferInfo.size > 0) {
                    val data = ByteArray(bufferInfo.size)
                    buffer.position(bufferInfo.offset)
                    buffer.get(data, 0, bufferInfo.size)
                    val keyFrame = bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0
                    val params: ByteArray? = runCatching { readCsd(encoder.outputFormat) }.getOrNull() ?: csd
                    // 关键帧前补一份参数集：车机每次都是按关键帧前的 SPS/PPS 配解码器的。
                    if (keyFrame && params != null && params.isNotEmpty() && !startsWithParamSets(data)) {
                        val merged = ByteArray(params.size + data.size)
                        System.arraycopy(params, 0, merged, 0, params.size)
                        System.arraycopy(data, 0, merged, params.size, data.size)
                        write(merged)
                    } else {
                        write(data)
                    }
                }
            } finally {
                encoder.releaseOutputBuffer(index, false)
            }
        }
    }

    private fun write(data: ByteArray) {
        val out = output ?: return
        try {
            MirrorProtocol.writeFrame(out, data, 0, data.size)
        } catch (e: Exception) {
            // 车机那头断了：停止，由界面提示。
            stopped = true
            onState(State.Stopped)
        }
    }

    /** 从编码器输出格式里取 SPS/PPS（csd-0 / csd-1 各是一段起始码开头的 NAL）。 */
    private fun readCsd(format: MediaFormat): ByteArray? {
        val list = ArrayList<ByteArray>(2)
        list += format.getByteBuffer("csd-0")?.let { buffer ->
            ByteArray(buffer.remaining()).also { buffer.get(it); buffer.rewind() }
        } ?: return null
        format.getByteBuffer("csd-1")?.let { buffer ->
            list += ByteArray(buffer.remaining()).also { buffer.get(it); buffer.rewind() }
        }
        val total = list.sumOf { it.size }
        val out = ByteArray(total)
        var at = 0
        for (part in list) {
            System.arraycopy(part, 0, out, at, part.size)
            at += part.size
        }
        return out
    }

    /** 这一帧是不是已经自带参数集（开头就是 SPS(7) 或 PPS(8)）。 */
    private fun startsWithParamSets(data: ByteArray): Boolean {
        var i = 0
        // 越过起始码 00 00 00 01 或 00 00 01
        while (i + 3 < data.size && data[i].toInt() == 0 && data[i + 1].toInt() == 0) {
            if (data[i + 2].toInt() == 1) {
                val type = data[i + 3].toInt() and 0x1F
                return type == 7 || type == 8
            }
            i++
        }
        return false
    }

    companion object {
        private const val MIME = MediaFormat.MIMETYPE_VIDEO_AVC
        private const val BITRATE = 4_500_000
        private const val CONNECT_TIMEOUT_MS = 4_000
        private const val DEQUEUE_TIMEOUT_US = 10_000L
    }
}
