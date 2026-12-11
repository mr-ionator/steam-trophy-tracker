package io.github.mrionator.trophytracker.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.mrionator.trophytracker.data.db.GameProgress
import io.github.mrionator.trophytracker.data.db.RecentUnlock
import io.github.mrionator.trophytracker.ui.components.EmptyState
import io.github.mrionator.trophytracker.ui.components.ProgressBar
import io.github.mrionator.trophytracker.ui.components.RemoteIcon
import io.github.mrionator.trophytracker.ui.theme.Gold
import io.github.mrionator.trophytracker.util.Format

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenGame: (Long) -> Unit,
    onOpenAchievement: (Long, String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    RequestNotificationPermission()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        state.settings.avatarUrl?.let {
                            AsyncImage(it, null, Modifier.size(32.dp).clip(CircleShape))
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(state.settings.personaName ?: "Library", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = !state.sync.running) {
                        Icon(Icons.Outlined.Sync, "Sync now")
                    }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, "Settings") }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.sync.running && !state.sync.full,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item { SyncBanner(state) }
                if (state.games.isNotEmpty() || state.query.isNotEmpty()) {
                    item { Summary(state) }
                    if (state.recent.isNotEmpty() && state.query.isEmpty()) {
                        item { RecentUnlocks(state.recent, onOpenAchievement) }
                    }
                    item {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = viewModel::onQuery,
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            placeholder = { Text("Search games") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LibrarySort.entries.forEach { s ->
                                FilterChip(selected = state.sort == s, onClick = { viewModel.onSort(s) }, label = { Text(s.label) })
                            }
                        }
                    }
                    items(state.games, key = { it.game.appId }) { game ->
                        GameRow(game, onClick = { onOpenGame(game.game.appId) })
                    }
                } else if (!state.loading && !state.sync.running) {
                    item {
                        EmptyState(
                            Icons.Outlined.EmojiEvents,
                            "No achievements yet",
                            "Pull down to sync. Only games you have played and that have achievements show up here.",
                            Modifier.height(400.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncBanner(state: LibraryState) {
    val sync = state.sync
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when {
            sync.running && sync.full -> {
                val label = if (sync.total > 0) "Importing your library: ${sync.done} of ${sync.total} games" else "Importing your library…"
                Text(label, style = MaterialTheme.typography.bodyMedium)
                if (sync.total > 0) {
                    LinearProgressIndicator(progress = { sync.done.toFloat() / sync.total }, Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            state.settings.lastSyncError != null -> Text(
                state.settings.lastSyncError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            state.settings.lastSyncAt != null -> Text(
                "Synced ${Format.relativeTime(state.settings.lastSyncAt)} · checks ${Format.interval(state.settings.syncIntervalMinutes).lowercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Summary(state: LibraryState) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceAround) {
            Stat(state.totalUnlocked.toString(), "achievements")
            Stat(state.perfectGames.toString(), "perfect games")
            Stat("${(state.averageCompletion * 100).toInt()}%", "avg. completion")
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RecentUnlocks(recent: List<RecentUnlock>, onOpen: (Long, String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Recently earned", style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(recent, key = { "${it.achievement.appId}/${it.achievement.apiName}" }) { r ->
                Column(
                    Modifier.width(88.dp).clickable { onOpen(r.achievement.appId, r.achievement.apiName) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RemoteIcon(r.achievement.iconUrl, 64.dp)
                    Text(
                        r.achievement.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    r.achievement.unlockTime?.let {
                        Text(Format.relativeTime(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun GameRow(progress: GameProgress, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RemoteIcon(progress.game.toModel().iconUrl, 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(progress.game.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                ProgressBar(progress.fraction, Modifier.fillMaxWidth().height(6.dp))
                Row {
                    Text(
                        "${progress.unlocked} / ${progress.total}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${(progress.fraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (progress.isPerfect) Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Android 13+ needs a runtime grant before unlock notifications can show. Asked once, on first visit. */
@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
