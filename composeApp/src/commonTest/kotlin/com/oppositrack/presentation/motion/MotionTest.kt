package com.oppositrack.presentation.motion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * V-07 · el movimiento de la interfaz debe durar entre 200 y 300 ms y
 * desaparecer cuando el sistema pide reducir el movimiento.
 */
class MotionTest {

    @Test
    fun constantsStayWithinTheRequestedRange() {
        assertTrue(
            TabTransitionMillis in 200..300,
            "TabTransitionMillis debe estar entre 200 y 300 ms, era $TabTransitionMillis"
        )
        assertTrue(
            CompletionMillis in 200..300,
            "CompletionMillis debe estar entre 200 y 300 ms, era $CompletionMillis"
        )
    }

    @Test
    fun keepsBaseDurationWhenMotionIsAllowed() {
        assertEquals(TabTransitionMillis, motionDurationMillis(TabTransitionMillis, reduceMotion = false))
        assertEquals(CompletionMillis, motionDurationMillis(CompletionMillis, reduceMotion = false))
    }

    @Test
    fun durationIsZeroWhenReducingMotion() {
        assertEquals(0, motionDurationMillis(TabTransitionMillis, reduceMotion = true))
        assertEquals(0, motionDurationMillis(CompletionMillis, reduceMotion = true))
    }

    @Test
    fun slideDirectionFollowsTabOrder() {
        assertEquals(1, tabSlideDirection(fromIndex = 0, toIndex = 1))
        assertEquals(1, tabSlideDirection(fromIndex = 0, toIndex = 3))
        assertEquals(-1, tabSlideDirection(fromIndex = 3, toIndex = 0))
        assertEquals(-1, tabSlideDirection(fromIndex = 2, toIndex = 1))
        assertEquals(0, tabSlideDirection(fromIndex = 2, toIndex = 2))
    }
}
