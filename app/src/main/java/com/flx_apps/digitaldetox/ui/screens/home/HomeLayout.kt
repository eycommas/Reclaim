package com.flx_apps.digitaldetox.ui.screens.home

import androidx.annotation.StringRes
import androidx.datastore.preferences.core.stringPreferencesKey
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.data.DataStoreProperty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The two parts of the first page: the day in numbers on a block of color, and what lies below. */
enum class HomeZone(@StringRes val label: Int) {
    NUMBERS(R.string.home_zone_numbers),
    GROUPS(R.string.home_zone_groups),
}

/** What the first page is made of. The order here is the one it starts out with. */
enum class HomeSection(
    @StringRes val label: Int,
    /** A section keeps to its part of the page. */
    val zone: HomeZone,
    /** Two of these next to each other share a row. */
    val isHalf: Boolean,
) {
    SCREEN_TIME(R.string.usageStats_screenTime, HomeZone.NUMBERS, false),
    UNLOCKS(R.string.usageStats_screenUnlocks, HomeZone.NUMBERS, true),
    REELS(R.string.reels_title, HomeZone.NUMBERS, true),
    FIRST_GROUP(R.string.home_section_firstGroup, HomeZone.GROUPS, false),
    NEXT_GROUPS(R.string.home_section_nextGroups, HomeZone.GROUPS, false),
    PAUSE(R.string.feature_pause, HomeZone.GROUPS, true),
    BRAKE(R.string.feature_brake, HomeZone.GROUPS, true),
}

/** The user's own arrangement of the first page. */
data class HomeLayout(val order: List<HomeSection>, val hidden: Set<HomeSection> = emptySet()) {
    fun of(zone: HomeZone): List<HomeSection> = order.filter { it.zone == zone }

    /** With [section] at [index] of its own part of the page. */
    fun moved(section: HomeSection, index: Int): HomeLayout {
        val zone = of(section.zone) - section
        val moved = zone.take(index) + section + zone.drop(index)
        return copy(order = HomeZone.entries.flatMap { if (it == section.zone) moved else of(it) })
    }

    /** The rows of [zone]: what [shows] leaves of its sections, halves in pairs where they meet. */
    fun rows(zone: HomeZone, shows: (HomeSection) -> Boolean = { true }): List<List<HomeSection>> {
        val rows = mutableListOf<List<HomeSection>>()
        of(zone).filter { it !in hidden && shows(it) }.forEach { section ->
            val last = rows.lastOrNull()
            if (section.isHalf && last?.size == 1 && last.single().isHalf) {
                rows[rows.lastIndex] = last + section
            } else {
                rows += listOf(section)
            }
        }
        return rows
    }

    /** The order with a minus before what is hidden: "SCREEN_TIME,-REELS,…". */
    fun encode() = order.joinToString(",") { if (it in hidden) "-${it.name}" else it.name }

    companion object {
        val Default = HomeLayout(HomeSection.entries)

        /**
         * Reads what [encode] wrote. A name this version does not know is skipped, and a section
         * the text does not have yet goes to the end, so an update never loses either.
         */
        fun decode(text: String): HomeLayout {
            val named = text.split(",").mapNotNull { part ->
                HomeSection.entries.find { it.name == part.removePrefix("-") }?.let { it to part.startsWith("-") }
            }.distinctBy { it.first }
            return HomeLayout(
                // before 4.2 a section could stand anywhere, so the parts are told apart here
                order = (named.map { it.first } + (HomeSection.entries - named.map { it.first }.toSet()))
                    .sortedBy { it.zone },
                hidden = named.filter { it.second }.map { it.first }.toSet()
            )
        }
    }
}

object HomeLayoutSettings {
    private var persisted: String by DataStoreProperty(stringPreferencesKey("home_layout"), "")

    private val _layout = MutableStateFlow(HomeLayout.decode(persisted))
    val layout: StateFlow<HomeLayout> = _layout.asStateFlow()

    fun set(layout: HomeLayout) {
        persisted = layout.encode()
        _layout.value = layout
    }
}
