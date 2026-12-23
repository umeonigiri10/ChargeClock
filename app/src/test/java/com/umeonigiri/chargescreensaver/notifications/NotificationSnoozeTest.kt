package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSnoozeTest {

    @Test
    fun `held notification comes back after the idle time`() {
        assertFalse(NotificationSnooze.isDue(heldAtMs = 1_000L, lastInteractionMs = 0L, nowMs = 35_999L))
        assertTrue(NotificationSnooze.isDue(heldAtMs = 1_000L, lastInteractionMs = 0L, nowMs = 36_000L))
    }

    @Test
    fun `touching the screen delays the return`() {
        // 保留の 5 秒後に触った → そこから 35 秒
        assertFalse(NotificationSnooze.isDue(heldAtMs = 1_000L, lastInteractionMs = 6_000L, nowMs = 40_999L))
        assertTrue(NotificationSnooze.isDue(heldAtMs = 1_000L, lastInteractionMs = 6_000L, nowMs = 41_000L))
    }

    @Test
    fun `an interaction older than the hold does not shorten the wait`() {
        assertFalse(NotificationSnooze.isDue(heldAtMs = 10_000L, lastInteractionMs = 2_000L, nowMs = 44_999L))
        assertTrue(NotificationSnooze.isDue(heldAtMs = 10_000L, lastInteractionMs = 2_000L, nowMs = 45_000L))
    }

    @Test
    fun `the idle time can be overridden`() {
        assertTrue(
            NotificationSnooze.isDue(
                heldAtMs = 1_000L,
                lastInteractionMs = 0L,
                nowMs = 11_000L,
                idleMs = 10_000L
            )
        )
    }

    @Test
    fun `remaining time counts down`() {
        assertEquals(30_000L, NotificationSnooze.remainingMs(1_000L, 0L, 6_000L))
        assertEquals(0L, NotificationSnooze.remainingMs(1_000L, 0L, 100_000L))
    }
}
