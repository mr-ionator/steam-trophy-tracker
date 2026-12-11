package io.github.mrionator.trophytracker.core

import io.github.mrionator.trophytracker.core.model.Achievement
import io.github.mrionator.trophytracker.core.sync.AchievementDiff
import io.github.mrionator.trophytracker.core.sync.SyncEngine
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyncEngineTest {
    private val steam = FakeSteam()
    private val store = InMemoryStore()
    private var now = 10_000L
    private val engine = SyncEngine(steam, store, clock = { now })
    private val me = "76561197960287930"

    @Test fun firstFullSyncImportsWithoutNotifying() = runTest {
        steam.owned += listOf(game(1), game(2), game(3, playtime = 0))
        steam.progress[1] = mutableMapOf("A" to 500L, "B" to null)
        // Game 2 has no achievements, game 3 was never played.

        val report = engine.fullSync(me)

        assertTrue(report.newUnlocks.isEmpty())
        assertEquals(2, report.gamesChecked)
        assertEquals("Display A", store.achievements[1]!!.first { it.apiName == "A" }.displayName)
        assertEquals(10.0, store.achievements[1]!!.first().globalPercent)
        assertEquals(setOf(2L), store.noAchievements)
        assertEquals(10_000L, store.watermark)
    }

    @Test fun quickSyncReportsNewUnlockAndSkipsSchema() = runTest {
        steam.owned += game(1)
        steam.progress[1] = mutableMapOf("A" to 500L, "B" to null)
        engine.fullSync(me)
        val schemaCallsAfterImport = steam.schemaCalls

        now = 11_000
        steam.recent += game(1)
        steam.progress[1]!!["B"] = 10_500L
        val report = engine.quickSync(me)

        assertEquals(listOf("B"), report.newUnlocks.map { it.achievement.apiName })
        assertEquals("Display B", report.newUnlocks.single().achievement.displayName)
        assertEquals(schemaCallsAfterImport, steam.schemaCalls, "schema is reused from the store")
        assertEquals(11_000L, store.watermark)
    }

    @Test fun quickSyncChecksGameBeingPlayedEvenIfNotRecent() = runTest {
        engine.fullSync(me) // empty library, sets watermark
        now = 20_000
        steam.inGame = 7
        steam.progress[7] = mutableMapOf("X" to 15_000L, "Y" to 5_000L)

        val report = engine.quickSync(me)

        assertEquals(7L, report.inGameAppId)
        // X was earned after the last sync, Y long before: only X is news.
        assertEquals(listOf("X"), report.newUnlocks.map { it.achievement.apiName })
    }

    @Test fun gameUpdateWithNewAchievementsRefetchesSchema() = runTest {
        steam.owned += game(1)
        steam.progress[1] = mutableMapOf("A" to null)
        engine.fullSync(me)
        steam.recent += game(1)
        steam.progress[1]!!["DLC"] = null
        val before = steam.schemaCalls

        engine.quickSync(me)

        assertEquals(before + 1, steam.schemaCalls)
        assertEquals(2, store.achievements[1]!!.size)
    }

    @Test fun diffIgnoresAlreadyUnlocked() {
        fun a(name: String, unlocked: Boolean, t: Long? = null) =
            Achievement(1, name, name, "", null, null, false, unlocked, t, null)
        val before = listOf(a("A", true, 1), a("B", false))
        val after = listOf(a("A", true, 1), a("B", true, 50))
        assertEquals(listOf("B"), AchievementDiff.newUnlocks(before, after, watermark = 40).map { it.apiName })
        assertTrue(AchievementDiff.newUnlocks(emptyList(), after, watermark = null).isEmpty())
    }
}
