package io.github.mrionator.trophytracker.ui.game

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.mrionator.trophytracker.data.db.AchievementEntity
import io.github.mrionator.trophytracker.ui.components.ProgressBar
import io.github.mrionator.trophytracker.ui.components.RemoteIcon
import io.github.mrionator.trophytracker.ui.theme.Gold
import io.github.mrionator.trophytracker.util.Format

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(viewModel: GameViewModel, onBack: () -> Unit, onOpenAchievement: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val game = state.game

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(game?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (game != null) {
                        AsyncImage(
                            model = game.toModel().headerUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(460f / 215f).clip(RoundedCornerShape(12.dp)),
                        )
                    }
                    val fraction = if (state.total == 0) 0f else state.unlocked.toFloat() / state.total
                    ProgressBar(fraction, Modifier.fillMaxWidth().height(8.dp))
                    Row {
                        Text("${state.unlocked} of ${state.total} achievements", Modifier.weight(1f))
                        game?.let { Text(Format.playtime(it.playtimeMinutes) + " played", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AchievementFilter.entries.forEach { f ->
                            FilterChip(selected = state.filter == f, onClick = { viewModel.onFilter(f) }, label = { Text(f.label) })
                        }
                    }
                }
            }
            items(state.achievements, key = { it.apiName }) { a ->
                AchievementRow(a, onClick = { onOpenAchievement(a.apiName) })
            }
        }
    }
}

@Composable
private fun AchievementRow(a: AchievementEntity, onClick: () -> Unit) {
    val hiddenAndLocked = a.hidden && !a.unlocked
    ListItem(
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp),
        leadingContent = { RemoteIcon(if (a.unlocked) a.iconUrl else a.iconGrayUrl ?: a.iconUrl, 52.dp, grayscale = !a.unlocked) },
        headlineContent = { Text(a.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column {
                Text(
                    if (hiddenAndLocked) "Hidden achievement. Tap to reveal." else a.description,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    a.globalPercent?.let {
                        Text("${Format.percent(it)} of players", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(8.dp))
                    }
                    a.unlockTime?.takeIf { a.unlocked }?.let {
                        Text(Format.date(it), style = MaterialTheme.typography.labelSmall, color = Gold)
                    }
                }
            }
        },
        trailingContent = if (a.unlocked) {
            { Icon(Icons.Filled.CheckCircle, "Unlocked", tint = Gold) }
        } else {
            null
        },
        colors = ListItemDefaults.colors(),
    )
}
