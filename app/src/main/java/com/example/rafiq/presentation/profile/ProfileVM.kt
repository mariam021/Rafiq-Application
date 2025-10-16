package com.example.rafiq.presentation.profile

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.example.rafiq.data.local.user.User
import com.example.rafiq.data.model.user.UserRequest
import com.example.rafiq.domain.repo.user.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileVM @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    private val userId = try { userRepository.getCurrentUser() } catch (e: Exception) { -1 }
    val user: LiveData<User?> = if (userId != -1) userRepository.observeUser(userId).asLiveData() else MutableLiveData(null)

    private val _loading = MutableLiveData<Boolean>()
    val loading: LiveData<Boolean> = _loading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _profileUpdateSuccess = MutableLiveData<Boolean>()
    val profileUpdateSuccess: LiveData<Boolean> = _profileUpdateSuccess

    init {
        Log.d("ProfileVM", "Initialized with userId: $userId")
    }

    fun refreshUser() {
        viewModelScope.launch {
            if (userId == -1) {
                _error.value = "User not logged in"
                return@launch
            }
            _loading.value = true
            _error.value = null
            try {
                userRepository.fetchCurrentUser()
                Log.d("ProfileVM", "User data fetched from API and updated in Room")
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to load user profile"
                Log.e("ProfileVM", "Failed to refresh user: ${e.message}", e)
            } finally {
                _loading.value = false
            }
        }
    }

    fun updateUser(name: String?, phone: String?, password: String?, age: Int?, mac: String?, imageUri: Uri?, context: Context) {
        Log.d("ProfileVM", "updateUser called with: name=$name, phone=$phone, password=$password, age=$age, mac=$mac, imageUri=$imageUri")
        if (userId == -1) {
            _error.value = "User not logged in"
            Log.e("ProfileVM", "User not logged in")
            return
        }

        if (name.isNullOrBlank()) {
            _error.value = "Name cannot be empty"
            Log.e("ProfileVM", "Name cannot be empty")
            return
        }

        if (phone.isNullOrBlank()) {
            _error.value = "Phone number cannot be empty"
            Log.e("ProfileVM", "Phone number cannot be empty")
            return
        }

        if (mac != null && !mac.isEmpty() && !isValidMacAddress(mac)) {
            _error.value = "Invalid MAC address format. Use format like 00:1A:2B:3C:4D:5E"
            Log.e("ProfileVM", "Invalid MAC address")
            return
        }

        if (phone != null && !isValidPhoneNumber(phone)) {
            _error.value = "Invalid phone number format"
            Log.e("ProfileVM", "Invalid phone number")
            return
        }

        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                val imagePath = imageUri?.toString() ?: user.value?.image ?: ""
                val userRequest = UserRequest(
                    name = name,
                    password = password,
                    age = age,
                    mac = mac,
                    phoneNumber = phone,
                    image = imagePath.ifEmpty { null }
                )

                Log.d("ProfileVM", "UserRequest created: $userRequest")
                val result = userRepository.updateUser(userId, userRequest, context)
                Log.d("ProfileVM", "Update result: $result")

                result.fold(
                    onSuccess = {
                        Log.d("ProfileVM", "User update success, phoneNumber=${it.phoneNumber}, mac=${it.mac}, image=${it.image}")
                        _profileUpdateSuccess.postValue(true)
                        refreshUser()
                    },
                    onFailure = { exception ->
                        _error.value = exception.message ?: "Failed to update profile"
                        Log.e("ProfileVM", "Failed to update user: ${exception.message}", exception)
                    }
                )
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to update profile"
                Log.e("ProfileVM", "Update user exception: ${e.message}", e)
            } finally {
                _loading.value = false
            }
        }
    }

    private fun isValidMacAddress(mac: String): Boolean {
        val macRegex = "^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$".toRegex()
        return macRegex.matches(mac)
    }

    private fun isValidPhoneNumber(phone: String): Boolean {
        return phone.length >= 7 && phone.all { it.isDigit() || it == '+' || it == '-' || it == ' ' }
    }

    fun clearError() {
        _error.value = null
    }

    fun clearProfileUpdateSuccess() {
        _profileUpdateSuccess.value = false
    }
}