package com.umeonigiri.chargescreensaver.data

import kotlin.concurrent.thread
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** v2.5.7: 更新チェック通信の中断（[UpdateHttpCancellation] と [UrlConnectionUpdateHttp]）を確かめる。 */
class UpdateHttpCancellationTest {

    @Test
    fun `中断済みのハンドルでは接続を開かずに null を返す`() {
        val cancellation = UpdateHttpCancellation()
        cancellation.cancel()

        val response = UrlConnectionUpdateHttp(cancellation = cancellation)
            .getText("http://127.0.0.1:1/never-connected")

        assertNull(response)
        assertTrue(cancellation.isCancelled)
    }

    @Test
    fun `通信中に cancel すると応答待ちの接続を切って null で戻る`() {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val accepted = CountDownLatch(1)
        val releaseServer = CountDownLatch(1)
        thread(start = true, isDaemon = true) {
            runCatching {
                server.accept().use { socket ->
                    accepted.countDown()
                    // 応答を書かずに待つ（クライアントは responseCode の読み取りでブロックする）。
                    releaseServer.await(15, TimeUnit.SECONDS)
                    socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\n{}".toByteArray())
                    socket.getOutputStream().flush()
                }
            }
        }

        val cancellation = UpdateHttpCancellation()
        val response = AtomicReference<UpdateHttpResponse?>()
        val elapsedMs = AtomicLong(-1)
        val client = thread(start = true, isDaemon = true) {
            val start = System.nanoTime()
            response.set(
                UrlConnectionUpdateHttp(
                    connectTimeoutMs = 2_000,
                    readTimeoutMs = 10_000,
                    cancellation = cancellation
                ).getText("http://127.0.0.1:${server.localPort}/catalog.json")
            )
            elapsedMs.set((System.nanoTime() - start) / 1_000_000)
        }

        try {
            assertTrue("接続がサーバーに届く", accepted.await(3, TimeUnit.SECONDS))
            Thread.sleep(100)
            val cancelAt = System.nanoTime()
            cancellation.cancel()
            client.join(3_000)
            val afterCancelMs = (System.nanoTime() - cancelAt) / 1_000_000

            assertFalse("cancel 後すぐに通信が戻る（readTimeout の10秒を待たない）", client.isAlive)
            assertNull("中断されたので結果は null", response.get())
            assertTrue("cancel から戻るまでが3秒以内: ${afterCancelMs}ms", afterCancelMs < 3_000)
            assertTrue("合計も10秒未満: ${elapsedMs.get()}ms", elapsedMs.get() in 0..9_000)
        } finally {
            releaseServer.countDown()
            runCatching { server.close() }
        }
    }

    @Test
    fun `attach した接続は cancel で切断され 二度呼びでも例外にしない`() {
        val cancellation = UpdateHttpCancellation()
        val conn = URL("http://127.0.0.1:1/never").openConnection() as HttpURLConnection
        cancellation.attach(conn)
        cancellation.cancel()
        assertTrue(cancellation.isCancelled)
        cancellation.detach(conn)
        cancellation.cancel() // 二度呼びも安全
        cancellation.detach(null)
        // cancel 後に attach しても例外にならず、中断済みのまま。
        cancellation.attach(conn)
        assertTrue(cancellation.isCancelled)
    }
}
