package io.github.mrionator.trophytracker.ui.achievement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mrionator.trophytracker.AppContainer
import io.github.mrionator.trophytracker.core.youtube.WalkthroughFinder
import io.github.mrionator.trophytracker.core.youtube.WalkthroughResult
import io.github.mrionator.trophytracker.data.db.AchievementEntity
import io.github.mrionator.trophytracker.data.db.GameEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface VideoState {
    data object Loading : VideoState
    data class Done(val result: WalkthroughResult) : VideoState
}

data class AchievementState(
    val game: GameEntity? = null,
    val achievement: AchievementEntity? = null,
    val video: VideoState = VideoState.Loading,
    val revealed: Boolean = false,
) {
    val youTubeSearchUrl: String?
        get() = if (game != null && achievement != null) {
            WalkthroughFinder.searchUrl(game.name, achievement.displayName)
        } else {
            null
        }
}

class AchievementViewModel(
    private val container: AppContainer,
    private val appId: Long,
    private val apiName: String,
) : ViewModel() {
    private val repo = container.repository
    private val video = MutableStateFlow<VideoState>(VideoState.Loading)
    private val revealed = MutableStateFlow(false)
    private var lookup: Job? = null

    val state: StateFlow<AchievementState> = combine(
        repo.game(appId), repo.achievement(appId, apiName), video, revealed,
    ) { game, achievement, v, r -> AchievementState(game, achievement, v, r) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AchievementState())

    init {
        loadVideo(refresh = false)
    }

    fun reveal() { revealed.value = true }

    fun loadVideo(refresh: Boolean) {
        lookup?.cancel()
        lookup = viewModelScope.launch {
            video.value = VideoState.Loading
            val game = repo.game(appId).filterNotNull().first()
            val achievement = repo.achievement(appId, apiName).filterNotNull().first()
            video.value = VideoState.Done(
                repo.walkthrough(appId, apiName, game.name, achievement.displayName, refresh),
            )
        }
    }
}
