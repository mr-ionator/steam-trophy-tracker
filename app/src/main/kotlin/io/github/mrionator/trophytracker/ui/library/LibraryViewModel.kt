package io.github.mrionator.trophytracker.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mrionator.trophytracker.AppContainer
import io.github.mrionator.trophytracker.data.db.GameProgress
import io.github.mrionator.trophytracker.data.db.RecentUnlock
import io.github.mrionator.trophytracker.data.settings.Settings
import io.github.mrionator.trophytracker.sync.SyncState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibrarySort(val label: String) { Recent("Recent"), Completion("Completion"), Name("A–Z") }

data class LibraryState(
    val loading: Boolean = true,
    val settings: Settings = Settings(),
    val games: List<GameProgress> = emptyList(),
    val recent: List<RecentUnlock> = emptyList(),
    val sync: SyncState = SyncState(false, false, 0, 0),
    val query: String = "",
    val sort: LibrarySort = LibrarySort.Recent,
    val totalUnlocked: Int = 0,
    val perfectGames: Int = 0,
    val averageCompletion: Float = 0f,
)

class LibraryViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(LibrarySort.Recent)

    val state: StateFlow<LibraryState> = combine(
        repo.settings, repo.library, repo.recentUnlocks(10), repo.syncState,
        combine(query, sort) { q, s -> q to s },
    ) { settings, games, recent, sync, (q, s) ->
        val filtered = games
            .filter { q.isBlank() || it.game.name.contains(q.trim(), ignoreCase = true) }
            .let { list ->
                when (s) {
                    LibrarySort.Recent -> list.sortedByDescending { maxOf(it.game.lastPlayedAt, it.lastUnlockAt ?: 0) }
                    LibrarySort.Completion -> list.sortedWith(
                        compareByDescending<GameProgress> { it.fraction }.thenByDescending { it.unlocked },
                    )
                    LibrarySort.Name -> list.sortedBy { it.game.name.lowercase() }
                }
            }
        val started = games.filter { it.unlocked > 0 }
        LibraryState(
            loading = false,
            settings = settings,
            games = filtered,
            recent = recent,
            sync = sync,
            query = q,
            sort = s,
            totalUnlocked = games.sumOf { it.unlocked },
            perfectGames = games.count { it.isPerfect },
            averageCompletion = if (started.isEmpty()) 0f else started.map { it.fraction }.average().toFloat(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    fun onQuery(text: String) { query.value = text }
    fun onSort(value: LibrarySort) { sort.value = value }
    fun refresh() = repo.syncNow(full = false)

    /** Opening the app is a good moment to check for news, unless a check just happened. */
    fun onResume() {
        viewModelScope.launch {
            repo.ensureScheduled()
            val last = repo.settings.first().lastSyncAt ?: return@launch
            if (System.currentTimeMillis() / 1000 - last > RESUME_SYNC_AFTER_SECONDS) repo.syncNow(full = false)
        }
    }

    companion object {
        private const val RESUME_SYNC_AFTER_SECONDS = 120
    }
}
