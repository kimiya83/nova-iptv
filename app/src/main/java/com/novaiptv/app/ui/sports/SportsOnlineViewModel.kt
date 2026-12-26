package com.novaiptv.app.ui.sports

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.novaiptv.app.data.SportsProvidersPrefs
import com.novaiptv.app.data.sports.SportsDataRepository
import com.novaiptv.app.data.sports.SportsMatch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SportsOnlineState(
    val matches: List<SportsMatch> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

/** Holds the online match results, so they survive leaving and reopening the sports screen. */
class SportsOnlineViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SportsDataRepository(application)
    private val _state = MutableStateFlow(SportsOnlineState())
    val state: StateFlow<SportsOnlineState> = _state.asStateFlow()

    /** Refreshes until the caller is cancelled, so it only runs while the screen needs it. */
    suspend fun keepFresh(forceFirst: Boolean) {
        val context = getApplication<Application>()
        var force = forceFirst
        while (true) {
            _state.update { it.copy(loading = it.matches.isEmpty()) }
            val collected = ArrayList<SportsMatch>()
            var firstError: String? = null
            for (sport in SportsProvidersPrefs.selectedSports(context)) {
                repository.matches(sport, forceRefresh = force)
                    .onSuccess { collected.addAll(it) }
                    .onFailure { if (firstError == null) firstError = it.message }
            }
            _state.update { old ->
                // A failed refresh keeps the previous results on screen.
                val matches =
                    if (collected.isNotEmpty() || firstError == null) collected else old.matches
                SportsOnlineState(
                    matches = matches,
                    loading = false,
                    error = if (matches.isEmpty()) firstError else null
                )
            }
            force = true
            delay(SportsProvidersPrefs.refreshSeconds(context) * 1_000L)
        }
    }
}
