package io.github.mrionator.trophytracker

import io.github.mrionator.trophytracker.data.db.AchievementEntity
import io.github.mrionator.trophytracker.ui.game.AchievementFilter
import io.github.mrionator.trophytracker.ui.game.GameViewModel
import kotlin.test.Test
import kotlin.test.assertEquals

class AchievementSortTest {
    private fun a(name: String, unlocked: Boolean, time: Long? = null, percent: Double? = null) =
        AchievementEntity(1, name, name, "", null, null, false, unlocked, time, percent)

    private val all = listOf(
        a("old", true, time = 10),
        a("rare", false, percent = 1.0),
        a("new", true, time = 20),
        a("common", false, percent = 80.0),
        a("unknown", false),
    )

    @Test fun newestUnlocksThenEasiestLocked() = assertEquals(
        listOf("new", "old", "common", "rare", "unknown"),
        GameViewModel.sortForDisplay(all, AchievementFilter.All).map { it.apiName },
    )

    @Test fun filters() {
        assertEquals(listOf("new", "old"), GameViewModel.sortForDisplay(all, AchievementFilter.Unlocked).map { it.apiName })
        assertEquals(3, GameViewModel.sortForDisplay(all, AchievementFilter.Locked).size)
    }
}
