package com.example.rafiq.presentation.forgot_password

import android.util.Log
import androidx.lifecycle.ViewModel
import com.example.rafiq.data.remote.ForgotPasswordRequest
import com.example.rafiq.data.remote.VisionaryServices
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ForgotPasswordVM @Inject constructor(
    private val apiService: VisionaryServices
) : ViewModel() {

    suspend fun resetPassword(phone: String, newPassword: String): Boolean {
        return try {
            Log.d("ForgotPasswordVM", "Resetting password for phone: $phone")

            val request = ForgotPasswordRequest(phoneNumber = phone, newPassword = newPassword)
            val response = apiService.forgotPassword(request)
            Log.d("ForgotPasswordVM", "API response: ${response.code()}, success: ${response.isSuccessful}")

            if (response.isSuccessful) {
                Log.d("ForgotPasswordVM", "Password reset successful")
                true
            } else {
                Log.e("ForgotPasswordVM", "API error: ${response.errorBody()?.string()}")
                false
            }
        } catch (e: Exception) {
            Log.e("ForgotPasswordVM", "Exception during password reset: ${e.message}", e)
            false
        }
    }
}