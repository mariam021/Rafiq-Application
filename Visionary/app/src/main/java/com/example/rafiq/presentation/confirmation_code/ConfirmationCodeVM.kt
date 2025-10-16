package com.example.rafiq.presentation.confirmation_code

import android.util.Log
import androidx.lifecycle.ViewModel
import com.example.rafiq.data.remote.VerifyCodeRequest
import com.example.rafiq.data.remote.VisionaryServices
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ConfirmationCodeVM @Inject constructor(
    private val apiService: VisionaryServices
) : ViewModel() {

    suspend fun verifyResetCode(phone: String, code: String): Boolean {
        return try {
            Log.d("ConfirmationCodeVM", "Verifying reset code for phone: $phone, code: $code")

            val request = VerifyCodeRequest(phoneNumber = phone, code = code)
            val response = apiService.verifyResetCode(request)
            Log.d("ConfirmationCodeVM", "API response: ${response.code()}, success: ${response.isSuccessful}")

            if (response.isSuccessful) {
                val body = response.body()
                Log.d("ConfirmationCodeVM", "Response body: $body")

                val isVerified = body?.data?.verified == true || body?.success == true
                Log.d("ConfirmationCodeVM", "Code verification result: $isVerified")

                isVerified
            } else {
                Log.e("ConfirmationCodeVM", "API error: ${response.errorBody()?.string()}")
                false
            }
        } catch (e: Exception) {
            Log.e("ConfirmationCodeVM", "Exception during code verification: ${e.message}", e)
            false
        }
    }
}