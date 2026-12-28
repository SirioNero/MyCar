package io.github.sirionero.mycar.places

import io.github.sirionero.mycar.places.NearbyRule.Step
import org.junit.Assert.assertEquals
import org.junit.Test

class NearbyRuleTest {

    @Test
    fun neverAskedWithAnAreaToSend_theHomeAsksAndSendsNothing() {
        assertEquals(Step.ASK, NearbyRule.atSearch(NearbyChoice.UNASKED, hasArea = true))
    }

    @Test
    fun theAreaGoesOnlyAfterSearchNearby() {
        assertEquals(Step.WITH_AREA, NearbyRule.atSearch(NearbyChoice.NEAR, hasArea = true))
        assertEquals(Step.WORDS_ONLY, NearbyRule.atSearch(NearbyChoice.WORDS, hasArea = true))
    }

    @Test
    fun withNoArea_onlyTheWordsGoAndNobodyIsAsked() {
        // The map off, or showing half a continent: nothing to ask about, whatever was said.
        for (choice in NearbyChoice.entries) {
            assertEquals(Step.WORDS_ONLY, NearbyRule.atSearch(choice, hasArea = false))
        }
    }

    @Test
    fun noChoiceEverSendsTheAreaWithoutTheDriversYes() {
        for (choice in NearbyChoice.entries) for (hasArea in listOf(true, false)) {
            val step = NearbyRule.atSearch(choice, hasArea)
            if (step == Step.WITH_AREA) assertEquals(NearbyChoice.NEAR, choice)
        }
    }

    @Test
    fun theAnswerDecidesTheSearchThatWasPressed() {
        assertEquals(Step.WITH_AREA, NearbyRule.afterAnswer(near = true, hasArea = true))
        assertEquals(Step.WORDS_ONLY, NearbyRule.afterAnswer(near = false, hasArea = true))
        // The map was turned away while the question stood: no area any more.
        assertEquals(Step.WORDS_ONLY, NearbyRule.afterAnswer(near = true, hasArea = false))
    }
}
