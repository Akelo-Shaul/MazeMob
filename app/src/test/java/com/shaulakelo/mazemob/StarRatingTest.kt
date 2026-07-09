package com.shaulakelo.mazemob

import com.shaulakelo.mazemob.data.StarRating
import org.junit.Assert.assertEquals
import org.junit.Test

class StarRatingTest {

    @Test fun threeStars_whenBeatingBothTargets() {
        assertEquals(3, StarRating.stars(elapsedSeconds = 20, turns = 10, targetSeconds = 30, maxTurns = 20))
    }

    @Test fun twoStars_whenBeatingTimeOnly() {
        assertEquals(2, StarRating.stars(elapsedSeconds = 20, turns = 40, targetSeconds = 30, maxTurns = 20))
    }

    @Test fun twoStars_whenBeatingTurnsOnly() {
        assertEquals(2, StarRating.stars(elapsedSeconds = 40, turns = 10, targetSeconds = 30, maxTurns = 20))
    }

    @Test fun oneStar_whenBeatingNeither() {
        assertEquals(1, StarRating.stars(elapsedSeconds = 40, turns = 40, targetSeconds = 30, maxTurns = 20))
    }

    @Test fun thresholdsAreInclusive() {
        // Exactly meeting both targets still earns 3 stars.
        assertEquals(3, StarRating.stars(elapsedSeconds = 30, turns = 20, targetSeconds = 30, maxTurns = 20))
    }
}
