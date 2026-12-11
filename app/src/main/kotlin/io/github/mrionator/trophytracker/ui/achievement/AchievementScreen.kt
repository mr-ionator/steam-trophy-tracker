package io.github.mrionator.trophytracker.ui.achievement

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.mrionator.trophytracker.core.youtube.Walkthrough
import io.github.mrionator.trophytracker.core.youtube.WalkthroughResult
import io.github.mrionator.trophytracker.ui.components.RemoteIcon
import io.github.mrionator.trophytracker.ui.theme.Gold
import io.github.mrionator.trophytracker.util.Format

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementScreen(viewModel: AchievementViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val a = state.achievement
    val uri = LocalUriHandler.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.game?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        if (a == null) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RemoteIcon(if (a.unlocked) a.iconUrl else a.iconGrayUrl ?: a.iconUrl, 96.dp, grayscale = !a.unlocked, corner = 12.dp)
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(a.displayName, style = MaterialTheme.typography.headlineSmall)
                    if (a.unlocked) {
                        Text(
                            "Unlocked" + (a.unlockTime?.let { " " + Format.dateTime(it) } ?: ""),
                            color = Gold,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    } else {
                        Text("Locked", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                    }
                    a.globalPercent?.let {
                        Text("${Format.percent(it)} of players have this", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (a.hidden && !a.unlocked && !state.revealed) {
                Text(
                    "Hidden achievement. Tap to show the description, which may contain spoilers.",
                    modifier = Modifier.clickable(onClick = viewModel::reveal),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else if (a.description.isNotBlank()) {
                Text(a.description, style = MaterialTheme.typography.bodyLarge)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Video guide", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { viewModel.loadVideo(refresh = true) }) {
                    Icon(Icons.Outlined.Refresh, "Search again")
                }
            }

            when (val v = state.video) {
                VideoState.Loading -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is VideoState.Done -> when (val r = v.result) {
                    is WalkthroughResult.Found -> VideoCard(r.walkthrough) { uri.openUri(r.walkthrough.watchUrl) }
                    WalkthroughResult.NotFound -> Message("No good match found on YouTube for this one yet.")
                    WalkthroughResult.NoApiKey -> Message("Add a YouTube API key in Settings to see the best guide right here.")
                    WalkthroughResult.QuotaExceeded -> Message("Today's YouTube lookups are used up. Search YouTube directly below.")
                    is WalkthroughResult.Failed -> Message(r.message)
                }
            }

            state.youTubeSearchUrl?.let { url ->
                OutlinedButton(onClick = { uri.openUri(url) }, modifier = Modifier.fillMaxWidth()) {
                    Text("More guides on YouTube")
                }
            }
        }
    }
}

@Composable
private fun VideoCard(video: Walkthrough, onWatch: () -> Unit) {
    Card(
        onClick = onWatch,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
            )
            Box(
                Modifier.align(Alignment.Center).size(64.dp).clip(CircleShape).background(Color(0xCC000000)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(40.dp)) }
            video.durationSeconds?.let {
                Text(
                    Format.duration(it),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        .background(Color(0xCC000000), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(video.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(
                video.channelTitle.takeIf { it.isNotBlank() },
                video.viewCount?.let { Format.compactCount(it) + " views" },
            ).joinToString(" · ")
            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onWatch, modifier = Modifier.padding(top = 4.dp)) { Text("Watch on YouTube") }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
