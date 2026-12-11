package io.github.mrionator.trophytracker.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mrionator.trophytracker.AppContainer
import io.github.mrionator.trophytracker.data.db.AchievementEntity
import io.github.mrionator.trophytracker.data.db.GameEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class AchievementFilter(val label: String) { All("All"), Locked("Locked"), Unlocked("Unlocked") }

data class GameState(
    val game: GameEntity? = null,
    val achievements: List<AchievementEntity> = emptyList(),
    val unlocked: Int = 0,
    val total: Int = 0,
    val filter: AchievementFilter = AchievementFilter.All,
)

class GameViewModel(container: AppContainer, appId: Long) : ViewModel() {
    private val filter = MutableStateFlow(AchievementFilter.All)

    val state: StateFlow<GameState> = combine(
        container.repository.game(appId),
        container.repository.achievements(appId),
        filter,
    ) { game, all, f ->
        GameState(
            game = game,
            achievements = sortForDisplay(all, f),
            unlocked = all.count { it.unlocked },
            total = all.size,
            filter = f,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameState())

    fun onFilter(value: AchievementFilter) { filter.value = value }

    companion object {
        /**
         * Newest unlocks first, then locked ones from most to least common, since the common ones
         * are usually the easiest next targets.
         */
        fun sortForDisplay(all: List<AchievementEntity>, filter: AchievementFilter): List<AchievementEntity> {
            val unlocked = all.filter { it.unlocked }.sortedByDescending { it.unlockTime ?: 0 }
            val locked = all.filterNot { it.unlocked }.sortedByDescending { it.globalPercent ?: -1.0 }
            return when (filter) {
                AchievementFilter.All -> unlocked + locked
                AchievementFilter.Locked -> locked
                AchievementFilter.Unlocked -> unlocked
            }
        }
    }
}
