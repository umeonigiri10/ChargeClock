package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.2.0: 通知カードを複数並べたときのコンパクト化。
 * 1件は従来サイズのまま、枚数が増えるほど小さくなることを確かめる。
 */
class NotificationCardMetricsTest {

    @Test
    fun `a single card keeps the original size`() {
        val metrics = cardMetrics(1)
        assertEquals(46f, metrics.avatarSize.value, 0.001f)
        assertEquals(17f, metrics.titleFontSize, 0.001f)
        assertEquals(2, metrics.bodyMaxLines)
        assertTrue(metrics.showDismissHint)
    }

    @Test
    fun `two cards are more compact than one`() {
        val single = cardMetrics(1)
        val pair = cardMetrics(2)

        assertTrue(pair.avatarSize < single.avatarSize)
        assertTrue(pair.paddingVertical < single.paddingVertical)
        assertTrue(pair.titleFontSize < single.titleFontSize)
        assertTrue(pair.bodyFontSize < single.bodyFontSize)
        assertEquals(1, pair.bodyMaxLines)
        assertFalse(pair.showDismissHint)
    }

    @Test
    fun `three cards are the most compact`() {
        val pair = cardMetrics(2)
        val triple = cardMetrics(3)

        assertTrue(triple.avatarSize < pair.avatarSize)
        assertTrue(triple.paddingVertical < pair.paddingVertical)
        assertTrue(triple.titleFontSize < pair.titleFontSize)
        assertEquals(1, triple.bodyMaxLines)
        assertFalse(triple.showDismissHint)
    }

    @Test
    fun `more than three cards use the densest layout`() {
        assertEquals(cardMetrics(3), cardMetrics(5))
    }

    @Test
    fun `cards sit closer together as the stack grows`() {
        assertEquals(0f, cardGap(1).value, 0.001f)
        assertTrue(cardGap(2) > cardGap(1))
        assertTrue(cardGap(3) < cardGap(2))
    }
}
