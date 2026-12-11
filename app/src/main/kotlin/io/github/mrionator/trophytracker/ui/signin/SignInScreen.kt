package io.github.mrionator.trophytracker.ui.signin

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mrionator.trophytracker.ui.theme.Gold

@Composable
fun SignInScreen(viewModel: SignInViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.showSteamLogin) {
        SteamLoginWebView(
            loginUrl = viewModel.loginUrl,
            isCallback = viewModel::isCallback,
            onCallback = viewModel::onSteamCallback,
            onClose = viewModel::closeSteamLogin,
        )
        return
    }

    val uriHandler = LocalUriHandler.current
    Scaffold { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(56.dp), tint = Gold)
            Text("Trophy Tracker", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Follow your Steam achievements, get a ping when you earn a new one, and find a video guide for the ones you are missing.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (state.needsApiKey) {
                OutlinedTextField(
                    value = state.apiKeyText,
                    onValueChange = viewModel::onApiKeyText,
                    label = { Text("Steam Web API key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    supportingText = { Text("Free from Steam. It stays on this phone.") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { uriHandler.openUri("https://steamcommunity.com/dev/apikey") }) {
                    Text("Get a key from Steam")
                }
            }

            Button(
                onClick = viewModel::openSteamLogin,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Sign in through Steam") }

            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(Modifier.weight(1f))
                Text("  or  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(Modifier.weight(1f))
            }

            OutlinedTextField(
                value = state.profileText,
                onValueChange = viewModel::onProfileText,
                label = { Text("Steam profile link or ID") },
                placeholder = { Text("steamcommunity.com/id/yourname") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { viewModel.continueWithProfile() }),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = viewModel::continueWithProfile,
                enabled = !state.busy && state.profileText.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Continue with this profile") }

            if (state.busy) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Text(
                "Your Steam profile and its Game details must be public so achievements can be read.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Steam's own sign-in page. The app never sees the password: it only catches Steam's redirect,
 * which carries a signed claim of the SteamID that is then checked with Steam.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SteamLoginWebView(
    loginUrl: String,
    isCallback: (String) -> Boolean,
    onCallback: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sign in through Steam") },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close") }
                },
            )
        },
    ) { padding ->
        AndroidView(
            modifier = Modifier.fillMaxSize().padding(padding),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = object : WebViewClient() {
                        private var handled = false

                        private fun intercept(url: String): Boolean {
                            if (!isCallback(url)) return false
                            if (!handled) {
                                handled = true
                                onCallback(url)
                            }
                            return true
                        }

                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                            intercept(request.url.toString())

                        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                            if (intercept(url)) view.stopLoading() else super.onPageStarted(view, url, favicon)
                        }
                    }
                    loadUrl(loginUrl)
                }
            },
        )
    }
}
