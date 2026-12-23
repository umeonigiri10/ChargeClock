package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsLookupChooserTest {

    private val synced = LyricsSong(
        synced = listOf(LyricLine(1_000L, "同期")),
        plain = null,
        instrumental = false
    )
    private val plain = LyricsSong(synced = emptyList(), plain = "プレーン", instrumental = false)
    private val instrumental = LyricsSong(synced = emptyList(), plain = null, instrumental = true)

    private fun songOf(lookup: LyricsLookup): LyricsSong? =
        (lookup as? LyricsLookup.Found)?.song

    @Test
    fun `search result with synced lyrics beats a direct plain result`() {
        val result = LyricsLookupChooser.choose(direct = plain, searched = synced)
        assertEquals(synced, songOf(result))
    }

    @Test
    fun `direct synced lyrics are used when search has none`() {
        val result = LyricsLookupChooser.choose(direct = synced, searched = plain)
        assertEquals(synced, songOf(result))
    }

    @Test
    fun `plain lyrics are kept when nothing is synced`() {
        val result = LyricsLookupChooser.choose(direct = null, searched = plain)
        assertEquals(plain, songOf(result))
    }

    @Test
    fun `instrumental info is kept only when there is nothing better`() {
        assertTrue(songOf(LyricsLookupChooser.choose(instrumental, null))!!.instrumental)
        assertEquals(synced, songOf(LyricsLookupChooser.choose(instrumental, synced)))
    }

    @Test
    fun `nothing found at all is reported as not found`() {
        assertEquals(LyricsLookup.NotFound, LyricsLookupChooser.choose(null, null))
    }
}
