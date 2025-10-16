package com.example.rafiq.presentation.logIn

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rafiq.domain.repo.user.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class LogInVM @Inject constructor(
    val repository: UserRepository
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

//    fun forgotPassword(phoneNumber: String, newPassword: String) {
//        viewModelScope.launch {
//            try {
//                val response = repository.forgotPassword(phoneNumber, newPassword)
//                if (response.isSuccessful) {
//                    // Inform the user with a success message
//                    _authState.value = AuthState.Error("A reset link has been sent to your phone.", false)
//                } else {
//                    val error = response.errorBody()?.string() ?: "Unknown error"
//                    _authState.value = AuthState.Error(error)
//                }
//            } catch (e: IOException) {
//                _authState.value = AuthState.Error("Network error. Please try again.", isNetworkError = true)
//            } catch (e: Exception) {
//                _authState.value = AuthState.Error(e.message ?: "An unexpected error occurred")
//            }
//        }
//    }

    fun login(phoneNumber: String, password: String) {
        _authState.value = AuthState.Loading
        viewModelScope.launch {
            try {
                Log.d("LogInVM", "Attempting login for phone: $phoneNumber")
                val response = repository.login(phoneNumber, password)

                if (!response.isSuccessful) {
                    val errorMsg = response.errorBody()?.string() ?: "Login failed: ${response.code()}"
                    Log.e("LogInVM", "Login failed: $errorMsg")
                    _authState.postValue(AuthState.Error(errorMsg))
                    return@launch
                }

                val userResponse = response.body()
                if (userResponse == null) {
                    Log.e("LogInVM", "Empty response from server")
                    _authState.postValue(AuthState.Error("Empty response from server"))
                    return@launch
                }

                Log.d("LogInVM", "Login successful for user ID: ${userResponse.id}")
                _authState.postValue(
                    AuthState.Success(
                        userId = userResponse.id
                    )
                )

            } catch (e: IOException) {
                Log.e("LogInVM", "Network error during login", e)
                _authState.postValue(AuthState.Error("Network error", true))
            } catch (e: Exception) {
                Log.e("LogInVM", "Unexpected error during login", e)
                _authState.postValue(AuthState.Error(e.message ?: "Unknown error"))
            }
        }
    }

    fun resetAuthState() {
        Log.d("LogInVM", "Resetting auth state to Idle")
        _authState.value = AuthState.Idle
    }

    fun checkAuthStatus(): Boolean {
        val isLoggedIn = repository.isUserLoggedIn()
        Log.d("LogInVM", "Checking auth status: isLoggedIn = $isLoggedIn")
        return isLoggedIn
    }
}