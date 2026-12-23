package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** アニメーション速度0.75倍の計算が正しいことを確かめる。 */
class MotionScaleTest {

    @Test
    fun `速度スケールは0_75倍`() {
        assertEquals(0.75f, MOTION_SPEED_SCALE, 0f)
    }

    @Test
    fun `300msのアニメは400msになる`() {
        assertEquals(400, 300.motionMillis())
    }

    @Test
    fun `バネの剛性は0_5625倍になる`() {
        assertEquals(225f, Spring.StiffnessMediumLow.motionStiffness(), 0.001f)
    }

    @Test
    fun `springは減衰比を保ったまま剛性だけ下がる`() {
        val scaled = spring<Float>(dampingRatio = 0.82f, stiffness = 400f).slowerMotion() as SpringSpec<Float>
        assertEquals(0.82f, scaled.dampingRatio, 0f)
        assertEquals(225f, scaled.stiffness, 0.001f)
    }

    @Test
    fun `tweenは所要時間が4_3倍になる`() {
        val scaled = tween<Float>(durationMillis = 1200).slowerMotion() as TweenSpec<Float>
        assertEquals(1600, scaled.durationMillis)
    }

    @Test
    fun `MotionSchemeの全スペックが遅くなる`() {
        val base = MotionScheme.expressive()
        val slow = base.slowerMotion()
        val baseSpecs = listOf(
            base.defaultSpatialSpec<Float>(),
            base.fastSpatialSpec<Float>(),
            base.slowSpatialSpec<Float>(),
            base.defaultEffectsSpec<Float>(),
            base.fastEffectsSpec<Float>(),
            base.slowEffectsSpec<Float>(),
        )
        val slowSpecs = listOf(
            slow.defaultSpatialSpec<Float>(),
            slow.fastSpatialSpec<Float>(),
            slow.slowSpatialSpec<Float>(),
            slow.defaultEffectsSpec<Float>(),
            slow.fastEffectsSpec<Float>(),
            slow.slowEffectsSpec<Float>(),
        )
        baseSpecs.zip(slowSpecs).forEach { (before, after) ->
            val b = before as SpringSpec<Float>
            val a = after as SpringSpec<Float>
            assertEquals(b.dampingRatio, a.dampingRatio, 0f)
            assertEquals(b.stiffness * 0.5625f, a.stiffness, 0.01f)
            assertTrue(a.stiffness < b.stiffness)
        }
    }
}
