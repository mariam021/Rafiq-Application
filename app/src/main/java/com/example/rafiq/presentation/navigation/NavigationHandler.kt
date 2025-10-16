package com.example.rafiq.presentation.navigation

import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.example.rafiq.R
import com.example.rafiq.domain.repo.user.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class NavigationHandler(
    private val fragment: Fragment,
    private val userRepository: UserRepository
) {
    private var isNavigating = false
    private var safetyTimeoutJob: Job? = null
    private lateinit var mapLauncher: ActivityResultLauncher<Intent>

    // Initialize the handler and set up the map launcher
    fun initialize() {
        mapLauncher = fragment.registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            Log.d(TAG, "Returned from Google Maps with result code: ${result.resultCode}")
            // Explicitly reset navigation state when returning from Maps
            val userId = try {
                userRepository.getCurrentUser()
            } catch (e: Exception) {
                Log.e(TAG, "Error getting current user: ${e.message}")
                return@registerForActivityResult
            }
            resetNavigateState(userId)
        }
    }

    // Start observing navigation state changes
    fun startObserving(userId: Int) {
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            userRepository.observeUser(userId).collect { user ->
                Log.d(TAG, "User navigation state observed: ${user?.isnavigate}")
                if (user?.isnavigate == true && !isNavigating) {
                    launchGoogleMaps(userId)
                }
            }
        }

        // Ensure local-remote sync
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            userRepository.startIsNavigateObserver(userId)
        }
    }

    // Check and reset navigation state if needed (e.g., on resume)
    fun checkAndResetNavigateStateIfNeeded(userId: Int) {
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val user = userRepository.getLocal(userId)
            Log.d(TAG, "Checking local navigate state: ${user?.isnavigate}")
            if (user?.isnavigate == true) {
                Log.d(TAG, "isnavigate is still true, resetting")
                delay(200) // Allow pending operations to settle
                resetNavigateState(userId)
            }
        }
    }

    // Launch Google Maps without a predefined destination
    private fun launchGoogleMaps(userId: Int) {
        if (isNavigating) {
            Log.d(TAG, "Already navigating, skipping duplicate launch")
            return
        }

        isNavigating = true

        // Start safety timeout to reset state if needed
        startSafetyTimeout(userId)

        // Open Google Maps in navigation mode, using current location as start
        val gmmIntentUri = Uri.parse("google.navigation:q=")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).apply {
            setPackage("com.google.android.apps.maps")
        }

        try {
            Log.d(TAG, "Launching Google Maps for navigation")
            mapLauncher.launch(mapIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch Google Maps: ${e.message}", e)
            Toast.makeText(
                fragment.requireContext(),
                R.string.google_maps_error,
                Toast.LENGTH_SHORT
            ).show()
            isNavigating = false
            resetNavigateState(userId)
        }
    }

    // Start a safety timeout to reset navigation state if user doesn't return
    private fun startSafetyTimeout(userId: Int) {
        safetyTimeoutJob?.cancel()
        safetyTimeoutJob = fragment.viewLifecycleOwner.lifecycleScope.launch {
            delay(SAFETY_TIMEOUT_MS)
            Log.d(TAG, "Safety timeout reached, checking navigation state")
            checkAndResetNavigateStateIfNeeded(userId)
        }
    }

    // Reset the navigation state
    fun resetNavigateState(userId: Int = -1) {
        safetyTimeoutJob?.cancel()

        val actualUserId = if (userId != -1) userId else
            try { userRepository.getCurrentUser() } catch (e: Exception) { return }

        // Force both local and remote state updates
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            Log.d(TAG, "Force resetting navigation state for user $actualUserId")

            try {
                // First update local state immediately to prevent any further navigation triggers
                userRepository.updateLocalNavigateState(actualUserId, false)
                isNavigating = false

                // Then sync with remote
                val result = userRepository.syncNavigateState(actualUserId, false)
                result.onSuccess {
                    Log.d(TAG, "Navigation state reset successfully on API")
                }.onFailure { error ->
                    Log.e(TAG, "Failed to reset navigation state on API: ${error.message}")

                    // Retry the remote sync after a delay
                    fragment.viewLifecycleOwner.lifecycleScope.launch {
                        delay(1000)
                        userRepository.syncNavigateState(actualUserId, false)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in resetNavigateState: ${e.message}", e)
                // Make one final attempt to at least reset local state
                try {
                    userRepository.updateLocalNavigateState(actualUserId, false)
                    isNavigating = false
                } catch (innerEx: Exception) {
                    Log.e(TAG, "Critical error resetting local state: ${innerEx.message}", innerEx)
                }
            }
        }
    }

    fun resetNavigateState() {
        val userId = try {
            userRepository.getCurrentUser()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting current user: ${e.message}")
            return
        }

        resetNavigateState(userId)
    }

    fun cleanup() {
        safetyTimeoutJob?.cancel()
    }

    companion object {
        private const val TAG = "NavigationHandler"
        private const val SAFETY_TIMEOUT_MS = 1 * 60 * 1000L
    }
}