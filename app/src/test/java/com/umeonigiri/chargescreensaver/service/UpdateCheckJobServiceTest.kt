package com.umeonigiri.chargescreensaver.service

import com.umeonigiri.chargescreensaver.data.UpdateHttpCancellation
import kotlinx.coroutines.delay
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** v2.5.7: [UpdateCheckJobService] の中断（onStopJob / onDestroy）と jobFinished の扱いを確かめる。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateCheckJobServiceTest {

    private fun newService(): UpdateCheckJobService =
        Robolectric.buildService(UpdateCheckJobService::class.java).create().get()

    private fun awaitTrue(timeoutMs: Long = 3_000, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(10)
        }
        return condition()
    }

    @Test
    fun `onStopJob で実行中のコルーチンと HTTP 接続をキャンセルし jobFinished は呼ばない`() {
        val service = newService()
        val started = CountDownLatch(1)
        val cleanedUp = CountDownLatch(1)
        val cancellationRef = AtomicReference<UpdateHttpCancellation?>()

        service.checkRunner = { _, cancellation ->
            cancellationRef.set(cancellation)
            started.countDown()
            try {
                // 通信中を想定して中断されるまで待つ。
                delay(Long.MAX_VALUE)
            } finally {
                cleanedUp.countDown()
            }
        }

        assertTrue("onStartJob は true（まだ実行中）", service.onStartJob(null))
        assertTrue("実行が始まる", started.await(3, TimeUnit.SECONDS))
        val cancellation = cancellationRef.get()
        assertTrue(cancellation != null && !cancellation.isCancelled)
        assertFalse("実行中はまだ jobFinished を呼んでいない", shadowOf(service).isJobFinished)

        val wantsReschedule = service.onStopJob(null)

        assertFalse("定期ジョブなので再試行は要求しない", wantsReschedule)
        assertTrue("実行中のコルーチンがキャンセルされる", cleanedUp.await(3, TimeUnit.SECONDS))
        assertTrue("進行中の HTTP 接続も中断される", cancellation!!.isCancelled)
        Thread.sleep(200)
        assertFalse("中断後は jobFinished を呼ばない", shadowOf(service).isJobFinished)
    }

    @Test
    fun `onDestroy でも実行中のコルーチンと HTTP 接続をキャンセルする`() {
        val controller = Robolectric.buildService(UpdateCheckJobService::class.java).create()
        val service = controller.get()
        val started = CountDownLatch(1)
        val cleanedUp = CountDownLatch(1)
        val cancellationRef = AtomicReference<UpdateHttpCancellation?>()
        service.checkRunner = { _, cancellation ->
            cancellationRef.set(cancellation)
            started.countDown()
            try {
                delay(Long.MAX_VALUE)
            } finally {
                cleanedUp.countDown()
            }
        }

        service.onStartJob(null)
        assertTrue(started.await(3, TimeUnit.SECONDS))

        controller.destroy()

        assertTrue(cleanedUp.await(3, TimeUnit.SECONDS))
        assertTrue(cancellationRef.get()!!.isCancelled)
        Thread.sleep(200)
        assertFalse("onDestroy では jobFinished を呼ばない", shadowOf(service).isJobFinished)
    }

    @Test
    fun `正常に完了すると jobFinished を呼び その後の停止で二重に呼ばない`() {
        val service = newService()
        val done = CountDownLatch(1)
        service.checkRunner = { _, _ -> done.countDown() }

        assertTrue(service.onStartJob(null))
        assertTrue(done.await(3, TimeUnit.SECONDS))
        assertTrue("完了後に jobFinished が呼ばれる", awaitTrue { shadowOf(service).isJobFinished })
        assertFalse("再実行は要求しない", shadowOf(service).isRescheduleNeeded)

        // 完了済みのセッションへ遅れて onStopJob が来ても落ちず、状態は変わらない。
        service.onStopJob(null)
        Thread.sleep(200)
        assertTrue(shadowOf(service).isJobFinished)
        assertFalse(shadowOf(service).isRescheduleNeeded)
    }

    @Test
    fun `実行本体が例外を投げてもクラッシュせず jobFinished を呼ぶ`() {
        val service = newService()
        val done = CountDownLatch(1)
        service.checkRunner = { _, _ ->
            done.countDown()
            throw IllegalStateException("通信失敗を想定した例外")
        }

        assertTrue(service.onStartJob(null))
        assertTrue(done.await(3, TimeUnit.SECONDS))
        assertTrue("例外でも jobFinished は呼ばれる", awaitTrue { shadowOf(service).isJobFinished })
        assertFalse("再実行は要求しない", shadowOf(service).isRescheduleNeeded)
    }
}
