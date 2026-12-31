package io.github.gcbond.openhc.mirror

import android.os.Handler
import android.os.Looper
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * 车机侧的接收端：在 [MirrorProtocol.PORT] 上等手机连进来，收到码流就一帧一帧交给 [onFrame]。
 *
 * 只接一路（同时投两路画面没有意义，还抢带宽）；来第二路时直接断掉新的那一路。
 * 断线不报错：手机锁屏、走出热点范围都会断，等它自己重连即可（等下一个关键帧就能继续解）。
 * 所有回调在接收线程上；界面更新请自己切主线程。
 */
internal class MirrorServer(
    private val onState: (State) -> Unit,
    private val onHeader: (MirrorProtocol.Header) -> Unit,
    private val onFrame: (ByteArray) -> Unit,
) {

    sealed interface State {
        data object Stopped : State
        data class Listening(val port: Int) : State
        data class Connected(val peer: String) : State
        data class Failed(val reason: String) : State
    }

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var client: Socket? = null
    private val main = Handler(Looper.getMainLooper())

    /** 开始监听。已经有在跑的连接时什么也不做。任意线程调用。 */
    fun start() {
        if (!running.compareAndSet(false, true)) return
        thread(name = "HWCar-MirrorAccept", isDaemon = true) { acceptLoop() }
    }

    /** 停掉监听并断开当前连接。 */
    fun stop() {
        if (!running.compareAndSet(true, false)) return
        closeQuietly()
        post(State.Stopped)
    }

    private fun acceptLoop() {
        val socket = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(MirrorProtocol.PORT))
            }
        } catch (e: Exception) {
            running.set(false)
            post(State.Failed(e.message ?: "端口被占用"))
            return
        }
        serverSocket = socket
        post(State.Listening(MirrorProtocol.PORT))
        while (running.get()) {
            val incoming = try {
                socket.accept()
            } catch (e: Exception) {
                break
            }
            if (client != null && client?.isClosed == false) {
                // 已经有一路在投：后来的直接拒掉，不打断正在看的画面。
                runCatching { incoming.close() }
                continue
            }
            serve(incoming)
        }
        closeQuietly()
    }

    private fun serve(socket: Socket) {
        client = socket
        post(State.Connected(socket.inetAddress?.hostAddress ?: "手机"))
        try {
            socket.tcpNoDelay = true
            socket.soTimeout = SOCKET_TIMEOUT_MS
            DataInputStream(BufferedInputStream(socket.getInputStream(), 256 * 1024)).use { input ->
                val header = MirrorProtocol.readHeader(input)
                socket.soTimeout = 0
                onHeader(header)
                while (running.get()) {
                    val frame = MirrorProtocol.readFrame(input) ?: break
                    onFrame(frame)
                }
            }
        } catch (e: Exception) {
            // 断线、连接被重置都走这里：不算错误，回到等待状态继续收下一路。
        } finally {
            runCatching { socket.close() }
            client = null
            if (running.get()) post(State.Listening(MirrorProtocol.PORT))
        }
    }

    private fun closeQuietly() {
        runCatching { client?.close() }
        runCatching { serverSocket?.close() }
        client = null
        serverSocket = null
    }

    private fun post(state: State) {
        main.post { onState(state) }
    }

    private companion object {
        /** 握手阶段的超时：连上了却不发头（比如就是来探端口的），30 秒后放弃。 */
        const val SOCKET_TIMEOUT_MS = 30_000
    }
}
