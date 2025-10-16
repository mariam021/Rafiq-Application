package com.example.rafiq.presentation.signUp

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rafiq.data.auth.PrefsManager
import com.example.rafiq.data.model.user.UserRequest
import com.example.rafiq.domain.repo.user.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class SignUpVM @Inject constructor(
    private val userRepository: UserRepository,
    private val prefsManager: PrefsManager
) : ViewModel() {

    private val _authState = MutableLiveData<AuthState>(AuthState.Idle)
    val authState: LiveData<AuthState> get() = _authState

    sealed class AuthState {
        object Idle : AuthState()
        object Loading : AuthState()
        data class Success(
            val userId: Int
        ) : AuthState()
        data class Error(
            val errorMessage: String,
            val isNetworkError: Boolean = false
        ) : AuthState()
    }

    fun signUp(name: String, phoneNumber: String, password: String) {
        if (name.isBlank() || phoneNumber.isBlank() || password.isBlank()) {
            _authState.value = AuthState.Error("All fields are required")
            return
        }

        _authState.value = AuthState.Loading
        viewModelScope.launch {
            try {
                // First register the user
                val userRequest = UserRequest(
                    name = name,
                    password = password,
                    phoneNumber = phoneNumber
                )

                val registerResponse = userRepository.register(userRequest)

                if (!registerResponse.isSuccessful) {
                    val errorMsg = registerResponse.errorBody()?.string()
                        ?: "Registration failed: ${registerResponse.code()}"
                    _authState.postValue(AuthState.Error(errorMsg))
                    return@launch
                }

                // Then try to login
                try {
                    val loginResponse = userRepository.login(phoneNumber, password)

                    if (!loginResponse.isSuccessful) {
                        _authState.postValue(AuthState.Error(
                            "Registration successful but auto-login failed. Please log in manually."
                        ))
                        return@launch
                    }

                    val userResponse = loginResponse.body()
                    if (userResponse == null) {
                        _authState.postValue(AuthState.Error(
                            "Registration successful but auto-login returned empty response. Please log in manually."
                        ))
                        return@launch
                    }

                    // Authentication data is already stored in the repository login method
                    _authState.postValue(
                        AuthState.Success(
                            userId = userResponse.id
                        )
                    )
                } catch (e: Exception) {
                    // If auto-login fails, consider signup successful but notify user
                    _authState.postValue(AuthState.Error(
                        "Registration successful but auto-login failed: ${e.message}. Please log in manually."
                    ))
                }

            } catch (e: IOException) {
                _authState.postValue(AuthState.Error("Network error", true))
            } catch (e: Exception) {
                _authState.postValue(AuthState.Error(e.message ?: "Unknown error"))
            }
        }
    }

    fun resetAuthState() {
        _authState.value = AuthState.Idle
    }
}