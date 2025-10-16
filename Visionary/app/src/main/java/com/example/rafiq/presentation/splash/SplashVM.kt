package com.example.rafiq.presentation.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rafiq.data.auth.PrefsManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SplashVM @Inject constructor(
    private val prefsManager: PrefsManager
) : ViewModel() {
    private val _navigateTo = MutableStateFlow<SplashNavigation?>(null)
    val navigateTo = _navigateTo.asStateFlow()

    fun startSplashTimer() {
        viewModelScope.launch {
            delay(1500)

            val isLoggedIn = prefsManager.authToken != null && prefsManager.userId != -1

            _navigateTo.value = if (isLoggedIn) {
                SplashNavigation.MainFlow
            } else {
                SplashNavigation.AuthFlow
            }
        }
    }

    sealed class SplashNavigation {
        object MainFlow : SplashNavigation()
        object AuthFlow : SplashNavigation()
    }
}