package id.tuxlarped

import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Sends input commands as text lines to the Termux-side bridge (tux-input-bridge.py)
 * listening on 127.0.0.1:7777. Commands: kd/ku <keysym>, bd/bu <n>, wh up|down, ma <fx> <fy>.
 * Commands are dropped while the bridge is not connected, so no stale key-downs are replayed.
 */
class InputBridge(private val host: String = "127.0.0.1", private val port: Int = 7777) {
    private val queue = LinkedBlockingQueue<String>(4000)
    @Volatile private var running = false
    @Volatile var connected = false
        private set
    private var worker: Thread? = null

    fun start() {
        if (running) return
        running = true
        val t = Thread {
            while (running) {
                var socket: Socket? = null
                try {
                    val s = Socket()
                    socket = s
                    s.tcpNoDelay = true
                    s.connect(InetSocketAddress(host, port), 1500)
                    queue.clear()
                    connected = true
                    val out = s.getOutputStream()
                    while (running) {
                        val line = queue.poll(1, TimeUnit.SECONDS) ?: "ping"
                        out.write((line + "\n").toByteArray())
                        out.flush()
                    }
                } catch (_: InterruptedException) {
                } catch (_: Exception) {
                } finally {
                    connected = false
                    try { socket?.close() } catch (_: Exception) {}
                }
                if (running) {
                    try { Thread.sleep(1000) } catch (_: InterruptedException) {}
                }
            }
        }
        t.isDaemon = true
        t.name = "tux-input-bridge"
        worker = t
        t.start()
    }

    fun stop() {
        running = false
        worker?.interrupt()
        worker = null
    }

    private fun send(cmd: String) {
        if (connected) queue.offer(cmd)
    }

    fun key(name: String, down: Boolean) = send((if (down) "kd " else "ku ") + name)
    fun button(n: Int, down: Boolean) = send((if (down) "bd " else "bu ") + n)
    fun wheel(up: Boolean) = send(if (up) "wh up" else "wh down")
    fun moveAbs(fx: Float, fy: Float) = send(String.format(Locale.US, "ma %.4f %.4f", fx, fy))
}
