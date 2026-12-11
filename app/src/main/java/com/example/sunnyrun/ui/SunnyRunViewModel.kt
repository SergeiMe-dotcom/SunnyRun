package com.example.sunnyrun.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.sunnyrun.data.LocalPrefsRepository
import com.example.sunnyrun.data.PlayerRecords
import com.example.sunnyrun.game.BannerEvent
import com.example.sunnyrun.game.GamePhase
import com.example.sunnyrun.game.GameSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HudUiState(
    val phase: GamePhase = GamePhase.TITLE,
    val score: Int = 0,
    val distanceMeters: Int = 0,
    val runCoins: Int = 0,
    val speedMultiplier: Float = 1.0f,
    val hasShield: Boolean = false,
    val magnetFraction: Float = 0f,
    val multiplierFraction: Float = 0f,
    val activeBanner: BannerEvent? = null,
    val bestScore: Int = 0,
    val bestDistanceMeters: Int = 0,
    val lifetimeCoins: Int = 0,
    val isNewBest: Boolean = false,
    val soundEnabled: Boolean = true
)

class SunnyRunViewModel(
    private val prefsRepository: LocalPrefsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HudUiState())
    val uiState: StateFlow<HudUiState> = _uiState.asStateFlow()

    private var lastBannerSeq: Int = 0
    private var bannerClearJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepository.recordsFlow.collect { records: PlayerRecords ->
                _uiState.update { state ->
                    state.copy(
                        bestScore = records.bestScore,
                        bestDistanceMeters = records.bestDistanceMeters,
                        lifetimeCoins = records.lifetimeCoins,
                        soundEnabled = records.soundEnabled
                    )
                }
            }
        }
    }

    fun onGameSnapshot(snapshot: GameSnapshot) {
        val isNewBanner = snapshot.bannerEvent != null && snapshot.bannerSeq != lastBannerSeq
        if (isNewBanner) {
            lastBannerSeq = snapshot.bannerSeq
            bannerClearJob?.cancel()
            bannerClearJob = viewModelScope.launch {
                delay(1550L)
                _uiState.update { it.copy(activeBanner = null) }
            }
        }

        _uiState.update { state ->
            state.copy(
                phase = snapshot.phase,
                score = snapshot.score,
                distanceMeters = snapshot.distanceMeters,
                runCoins = snapshot.runCoins,
                speedMultiplier = snapshot.speedMultiplier,
                hasShield = snapshot.hasShield,
                magnetFraction = snapshot.magnetFraction,
                multiplierFraction = snapshot.multiplierFraction,
                activeBanner = if (isNewBanner) snapshot.bannerEvent else state.activeBanner,
                isNewBest = if (snapshot.phase == GamePhase.RUNNING || snapshot.phase == GamePhase.TITLE) {
                    false
                } else {
                    state.isNewBest
                }
            )
        }
    }

    fun onRunFinished(score: Int, distanceMeters: Int, runCoins: Int) {
        viewModelScope.launch {
            val achievedNewBest = prefsRepository.recordRunResult(score, distanceMeters, runCoins)
            _uiState.update { it.copy(isNewBest = achievedNewBest) }
        }
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        _uiState.update { it.copy(soundEnabled = next) }
        viewModelScope.launch {
            prefsRepository.setSoundEnabled(next)
        }
    }

    class Factory(private val repository: LocalPrefsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SunnyRunViewModel(repository) as T
        }
    }
}
