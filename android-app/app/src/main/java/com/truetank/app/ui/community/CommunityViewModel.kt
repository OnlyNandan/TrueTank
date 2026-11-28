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

    private val isDarkTheme = MutableStateFlow(true)
    private val distanceUnit = MutableStateFlow("KM")

    val uiState: StateFlow<CommunityUiState> = combine(
        communityRepository.observeUserProfile(),
        communityRepository.observeRecentVerifications(),
        refuelRepository.observePendingSyncCount(),
        isDarkTheme,
        distanceUnit
    ) { user, verifications, pendingCount, dark, unit ->
        CommunityUiState(
            user = user,
            recentVerifications = verifications,
            pendingSyncCount = pendingCount,
            isSupabaseConfigured = SupabaseConfig.isConfigured,
            isDarkTheme = dark,
            distanceUnit = unit
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CommunityUiState())

    fun toggleTheme(dark: Boolean) {
        isDarkTheme.value = dark
    }

    fun setDistanceUnit(unit: String) {
        distanceUnit.value = unit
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
