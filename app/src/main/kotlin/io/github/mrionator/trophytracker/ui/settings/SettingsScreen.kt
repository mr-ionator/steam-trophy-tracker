package io.github.mrionator.trophytracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.mrionator.trophytracker.data.settings.Settings
import io.github.mrionator.trophytracker.util.Format

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val uri = LocalUriHandler.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Section("Steam account")
            Row(verticalAlignment = Alignment.CenterVertically) {
                s.avatarUrl?.let { AsyncImage(it, null, Modifier.size(48.dp).clip(CircleShape)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.personaName ?: "Not signed in", style = MaterialTheme.typography.titleMedium)
                    s.steamId?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                TextButton(onClick = { confirmSignOut = true }) { Text("Sign out") }
            }

            HorizontalDivider()
            Section("Background sync")
            Text(
                "Steam does not push new achievements to apps, so the app checks your recently played games on a timer. " +
                    "While you are in a game it also checks every ${io.github.mrionator.trophytracker.sync.SyncScheduler.LIVE_DELAY_MINUTES} minutes. " +
                    "Shorter intervals mean faster alerts and slightly more battery.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Settings.INTERVAL_CHOICES.forEach { m ->
                    FilterChip(
                        selected = s.syncIntervalMinutes == m,
                        onClick = { viewModel.setInterval(m) },
                        label = { Text(Format.interval(m).removePrefix("Every ")) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Notify me about new achievements", Modifier.weight(1f))
                Switch(checked = s.notifyUnlocks, onCheckedChange = viewModel::setNotify)
            }
            OutlinedButton(onClick = viewModel::fullResync, modifier = Modifier.fillMaxWidth()) {
                Text("Re-import whole library")
            }

            HorizontalDivider()
            Section("API keys")
            KeyField(
                label = "Steam Web API key",
                saved = s.userSteamApiKey,
                hint = if (Settings.hasBuiltInSteamKey) "Optional. The app has a built-in key." else "Required for syncing.",
                onSave = viewModel::saveSteamKey,
            )
            TextButton(onClick = { uri.openUri("https://steamcommunity.com/dev/apikey") }) { Text("Get a Steam key") }
            KeyField(
                label = "YouTube Data API key",
                saved = s.userYouTubeApiKey,
                hint = if (Settings.hasBuiltInYouTubeKey) "Optional. The app has a built-in key." else
                    "Optional. Without it, guides open as a YouTube search.",
                onSave = viewModel::saveYouTubeKey,
            )
            TextButton(onClick = { uri.openUri("https://console.cloud.google.com/apis/library/youtube.googleapis.com") }) {
                Text("Get a YouTube key")
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("Your synced achievements are removed from this phone. Background sync stops.") },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; viewModel.signOut() }) { Text("Sign out") }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun KeyField(label: String, saved: String, hint: String, onSave: (String) -> Unit) {
    var text by rememberSaveable(saved) { mutableStateOf(saved) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        supportingText = { Text(hint) },
        trailingIcon = {
            if (text != saved) TextButton(onClick = { onSave(text) }) { Text("Save") }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
