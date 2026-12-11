package io.github.mrionator.trophytracker.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mrionator.trophytracker.AppContainer
import io.github.mrionator.trophytracker.core.model.SteamProfile
import io.github.mrionator.trophytracker.core.steam.ProfileInput
import io.github.mrionator.trophytracker.core.steam.SteamApiException
import io.github.mrionator.trophytracker.data.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class SignInState(
    val profileText: String = "",
    val apiKeyText: String = "",
    /** The key field shows only when the build has no key and the user has not saved one. */
    val needsApiKey: Boolean = !Settings.hasBuiltInSteamKey,
    val showSteamLogin: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
)

class SignInViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(SignInState())
    val state: StateFlow<SignInState> = _state.asStateFlow()

    val loginUrl: String get() = container.openId.loginUrl
    fun isCallback(url: String) = container.openId.isCallback(url)

    init {
        viewModelScope.launch {
            val saved = container.settings.settings.first().userSteamApiKey
            _state.update { it.copy(apiKeyText = saved, needsApiKey = !Settings.hasBuiltInSteamKey) }
        }
    }

    fun onProfileText(text: String) = _state.update { it.copy(profileText = text, error = null) }
    fun onApiKeyText(text: String) = _state.update { it.copy(apiKeyText = text, error = null) }

    fun openSteamLogin() {
        if (!checkKey()) return
        _state.update { it.copy(showSteamLogin = true, error = null) }
    }

    fun closeSteamLogin() = _state.update { it.copy(showSteamLogin = false) }

    /** Called with Steam's redirect. Confirms it with Steam, then continues like a typed profile. */
    fun onSteamCallback(url: String) {
        _state.update { it.copy(showSteamLogin = false) }
        run {
            val steamId = container.openId.verify(url)
            container.repository.lookUpProfile(steamId)
        }
    }

    fun continueWithProfile() {
        if (!checkKey()) return
        val input = ProfileInput.parse(state.value.profileText)
        if (input == null) {
            _state.update { it.copy(error = "Enter a Steam profile link, custom URL name or 17-digit SteamID.") }
            return
        }
        run { container.repository.lookUpProfile(input) }
    }

    private fun checkKey(): Boolean {
        val s = state.value
        if (s.needsApiKey && s.apiKeyText.isBlank()) {
            _state.update { it.copy(error = "Add a Steam Web API key first.") }
            return false
        }
        return true
    }

    private fun run(lookUp: suspend () -> SteamProfile) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            try {
                if (state.value.needsApiKey) container.repository.setSteamApiKey(state.value.apiKeyText)
                val profile = lookUp()
                if (!profile.isPublic) {
                    _state.update { it.copy(busy = false, error = PRIVATE_MESSAGE) }
                    return@launch
                }
                container.repository.signIn(profile)
                // The app's root observes settings and moves to the library on its own.
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = e.toMessage()) }
            }
        }
    }

    private fun Exception.toMessage(): String = when (this) {
        is SteamApiException.InvalidApiKey -> "Steam rejected the API key. Check it at steamcommunity.com/dev/apikey."
        is SteamApiException.PrivateProfile -> PRIVATE_MESSAGE
        is SteamApiException -> message ?: "Steam error"
        is SecurityException -> "Steam sign-in could not be confirmed. Please try again."
        is IOException -> "No connection to Steam. Check your internet and try again."
        else -> message ?: "Something went wrong."
    }

    companion object {
        const val PRIVATE_MESSAGE =
            "This profile is private. In Steam, open Edit Profile > Privacy Settings and set My profile and Game details to Public."
    }
}
