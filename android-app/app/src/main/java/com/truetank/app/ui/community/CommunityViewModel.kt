package com.truetank.app.ui.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.truetank.app.data.local.OnboardingPreferences
import com.truetank.app.data.remote.SupabaseConfig
import com.truetank.app.domain.model.StationVerification
import com.truetank.app.domain.model.UserProfile
import com.truetank.app.domain.repository.CommunityRepository
import com.truetank.app.domain.repository.RefuelRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CommunityUiState(
    val user: UserProfile? = null,
    val recentVerifications: List<StationVerification> = emptyList(),
    val pendingSyncCount: Int = 0,
    val totalLogsCount: Int = 0,
    val trackedDistanceKm: Double = 0.0,
    val isSupabaseConfigured: Boolean = SupabaseConfig.isConfigured,
    val isDarkTheme: Boolean = true,
    val distanceUnit: String = "KM"
)

@HiltViewModel
class CommunityViewModel @Inject constructor(
    private val communityRepository: CommunityRepository,
    private val refuelRepository: RefuelRepository,
    private val onboardingPreferences: OnboardingPreferences
) : ViewModel() {

    private val distanceUnit = MutableStateFlow("KM")

    val uiState: StateFlow<CommunityUiState> = combine(
        communityRepository.observeUserProfile(),
        communityRepository.observeRecentVerifications(),
        refuelRepository.observePendingSyncCount(),
        refuelRepository.observeActiveLogs(),
        combine(onboardingPreferences.isDarkTheme, distanceUnit, ::Pair)
    ) { user, verifications, pendingCount, logs, (dark, unit) ->
        val trackedKm = logs.sumOf { (it.distanceDriven ?: 0.0).coerceAtLeast(0.0) }
        CommunityUiState(
            user = user,
            recentVerifications = verifications,
            pendingSyncCount = pendingCount,
            totalLogsCount = logs.size,
            trackedDistanceKm = trackedKm,
            isSupabaseConfigured = SupabaseConfig.isConfigured,
            isDarkTheme = dark,
            distanceUnit = unit
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CommunityUiState())

    fun toggleTheme(dark: Boolean) {
        onboardingPreferences.setDarkTheme(dark)
    }

    fun setDistanceUnit(unit: String) {
        distanceUnit.value = unit
    }

    fun updateDisplayName(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            communityRepository.updateDisplayName(trimmed)
        }
    }

    fun triggerSync() {
        viewModelScope.launch {
            communityRepository.triggerImmediateSync()
        }
    }

    fun replayOnboarding() {
        onboardingPreferences.resetOnboarding()
    }
}
