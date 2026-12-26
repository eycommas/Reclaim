package com.flx_apps.digitaldetox

import com.flx_apps.digitaldetox.ui.screens.home.HomeLayout
import com.flx_apps.digitaldetox.ui.screens.home.HomeSection
import com.flx_apps.digitaldetox.ui.screens.home.HomeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLayoutTest {
    @Test
    fun aLayoutFromBeforeThePartsKeepsItsOrderWithinEach() {
        val layout = HomeLayout.decode("SCREEN_TIME,BRAKE,UNLOCKS,-REELS,FIRST_GROUP,SOMETHING_ELSE,PAUSE")
        assertEquals(
            listOf(HomeSection.SCREEN_TIME, HomeSection.UNLOCKS, HomeSection.REELS), layout.of(HomeZone.NUMBERS)
        )
        assertEquals(
            // the one the text does not have goes to the end
            listOf(HomeSection.BRAKE, HomeSection.FIRST_GROUP, HomeSection.PAUSE, HomeSection.NEXT_GROUPS),
            layout.of(HomeZone.GROUPS)
        )
        assertEquals(setOf(HomeSection.REELS), layout.hidden)
        assertEquals(layout, HomeLayout.decode(layout.encode()))
    }

    @Test
    fun movingASectionLeavesTheOtherPartAlone() {
        val layout = HomeLayout.Default.moved(HomeSection.BRAKE, 0).moved(HomeSection.REELS, 0)
        assertEquals(
            listOf(HomeSection.REELS, HomeSection.SCREEN_TIME, HomeSection.UNLOCKS), layout.of(HomeZone.NUMBERS)
        )
        assertEquals(HomeSection.BRAKE, layout.of(HomeZone.GROUPS).first())
        assertEquals(HomeSection.entries.toSet(), layout.order.toSet())
    }

    @Test
    fun halvesPairUpOnlyWhereTheyMeet() {
        assertEquals(
            listOf(listOf(HomeSection.SCREEN_TIME), listOf(HomeSection.UNLOCKS, HomeSection.REELS)),
            HomeLayout.Default.rows(HomeZone.NUMBERS)
        )
        assertEquals(
            listOf(listOf(HomeSection.UNLOCKS), listOf(HomeSection.SCREEN_TIME), listOf(HomeSection.REELS)),
            HomeLayout.Default.moved(HomeSection.UNLOCKS, 0).rows(HomeZone.NUMBERS)
        )
    }
}
