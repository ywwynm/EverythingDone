package com.ywwynm.everythingdone.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechLandingGeometryTest {
    @Test fun visibleCardDoesNotMoveTheList() {
        assertEquals(0f, SpeechLandingGeometry.scrollDelta(160f, 340f, 100f, 800f), 0f)
    }
    @Test fun offscreenCardsScrollInEitherDirection() {
        assertEquals(-460f, SpeechLandingGeometry.scrollDelta(-360f, -100f, 100f, 800f), 0f)
        assertEquals(330f, SpeechLandingGeometry.scrollDelta(930f, 1130f, 100f, 800f), 0f)
    }
    @Test fun partiallyVisibleCardOnlyMovesTheClippedDistance() {
        assertEquals(-20f, SpeechLandingGeometry.scrollDelta(80f, 340f, 100f, 800f), 0f)
        assertEquals(30f, SpeechLandingGeometry.scrollDelta(600f, 830f, 100f, 800f), 0f)
    }
    @Test fun oversizedCardAlignsItsTopWithoutOscillation() {
        assertEquals(120f, SpeechLandingGeometry.scrollDelta(220f, 1120f, 100f, 800f), 0f)
        assertEquals(0f, SpeechLandingGeometry.scrollDelta(100f, 1000f, 100f, 800f), 0f)
    }
}
