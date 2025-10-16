package presentation.welcome

import androidx.lifecycle.ViewModel
import com.example.rafiq.data.auth.PrefsManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class WelcomeVM @Inject constructor(
    private val prefsManager: PrefsManager
) : ViewModel() {
    fun markWelcomeScreenSeen() {
        prefsManager.isFirstLaunch = false
    }
}