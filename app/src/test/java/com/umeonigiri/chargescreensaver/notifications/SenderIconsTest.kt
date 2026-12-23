package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.14: 通知アイコンの取得元の優先順位と、画像の縮小計算。
 * 「インスタのDMとかだったら送ってきた相手のアイコンを表示してほしい」への対応部分。
 */
class SenderIconsTest {

    @Test
    fun `messaging sender icon wins over everything else`() {
        val picked = SenderIcons.pick(
            setOf(
                SenderIconSource.MESSAGING_SENDER,
                SenderIconSource.MESSAGING_PERSON,
                SenderIconSource.LARGE_ICON,
                SenderIconSource.APP_ICON
            )
        )
        assertEquals(SenderIconSource.MESSAGING_SENDER, picked)
    }

    @Test
    fun `messaging person icon is used when messaging style has no sender icon`() {
        assertEquals(
            SenderIconSource.MESSAGING_PERSON,
            SenderIcons.pick(setOf(SenderIconSource.MESSAGING_PERSON, SenderIconSource.LARGE_ICON))
        )
    }

    @Test
    fun `large icon is used when no person icon is available`() {
        assertEquals(
            SenderIconSource.LARGE_ICON,
            SenderIcons.pick(setOf(SenderIconSource.LARGE_ICON, SenderIconSource.APP_ICON))
        )
    }

    @Test
    fun `app icon is the last resort even when nothing is available`() {
        assertEquals(SenderIconSource.APP_ICON, SenderIcons.pick(setOf(SenderIconSource.APP_ICON)))
        assertEquals(SenderIconSource.APP_ICON, SenderIcons.pick(emptySet()))
    }

    @Test
    fun `only the app icon counts as the fallback`() {
        assertTrue(SenderIcons.isSender(SenderIconSource.MESSAGING_SENDER))
        assertTrue(SenderIcons.isSender(SenderIconSource.MESSAGING_PERSON))
        assertTrue(SenderIcons.isSender(SenderIconSource.LARGE_ICON))
        assertFalse(SenderIcons.isSender(SenderIconSource.APP_ICON))
    }

    @Test
    fun `center crop of a square keeps the whole image`() {
        val crop = SenderIcons.centerCrop(100, 100)!!
        assertEquals(0, crop.left)
        assertEquals(0, crop.top)
        assertEquals(100, crop.side)
    }

    @Test
    fun `center crop of a wide image keeps the middle square`() {
        val crop = SenderIcons.centerCrop(400, 200)!!
        assertEquals(100, crop.left)
        assertEquals(0, crop.top)
        assertEquals(200, crop.side)
    }

    @Test
    fun `center crop of a tall image keeps the middle square`() {
        val crop = SenderIcons.centerCrop(300, 500)!!
        assertEquals(0, crop.left)
        assertEquals(100, crop.top)
        assertEquals(300, crop.side)
    }

    @Test
    fun `center crop rejects empty sizes`() {
        assertNull(SenderIcons.centerCrop(0, 100))
        assertNull(SenderIcons.centerCrop(100, 0))
        assertNull(SenderIcons.centerCrop(-1, -1))
    }

    @Test
    fun `small images are not enlarged`() {
        assertEquals(64 to 64, SenderIcons.scaledSize(64, 64))
    }

    @Test
    fun `large images are capped on the long side keeping the ratio`() {
        assertEquals(128 to 96, SenderIcons.scaledSize(256, 192))
        assertEquals(96 to 128, SenderIcons.scaledSize(192, 256))
    }

    @Test
    fun `scaled size never becomes zero`() {
        val (width, height) = SenderIcons.scaledSize(1000, 1)!!
        assertEquals(SenderIcons.MAX_SIDE_PX, width)
        assertEquals(1, height)
    }

    @Test
    fun `scaled size rejects empty sizes`() {
        assertNull(SenderIcons.scaledSize(0, 10))
        assertNull(SenderIcons.scaledSize(10, 0))
    }

    @Test
    fun `sample size is the smallest power of two that fits the cap`() {
        assertEquals(1, SenderIcons.sampleSize(128, 128))
        assertEquals(2, SenderIcons.sampleSize(256, 256))
        assertEquals(8, SenderIcons.sampleSize(1024, 1024))
        assertEquals(1, SenderIcons.sampleSize(0, 1024))
    }
}
