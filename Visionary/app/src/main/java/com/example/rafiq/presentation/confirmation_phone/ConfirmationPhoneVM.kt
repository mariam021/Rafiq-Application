package com.example.rafiq.presentation.confirmation_phone

import android.util.Log
import androidx.lifecycle.ViewModel
import com.example.rafiq.data.remote.VisionaryServices
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ConfirmationPhoneVM @Inject constructor(
    private val apiService: VisionaryServices
) : ViewModel() {

    suspend fun sendResetCode(phone: String): Boolean {
        return try {
            Log.d("ConfirmationPhoneVM", "Sending reset code with phone: $phone")

            val request = VisionaryServices.ResetCodeRequest(phoneNumber = phone)
            Log.d("ConfirmationPhoneVM", "Request body: $request")

            val response = apiService.sendResetCode(request)
            Log.d("ConfirmationPhoneVM", "API response: ${response.code()}, success: ${response.isSuccessful}")

            if (response.isSuccessful) {
                val body = response.body()
                Log.d("ConfirmationPhoneVM", "Response body: $body")
                val isSuccess = body?.success == true || response.code() == 200
                Log.d("ConfirmationPhoneVM", "Send code result: $isSuccess")
                isSuccess
            } else {
                Log.e("ConfirmationPhoneVM", "API error: ${response.errorBody()?.string()}")
                false
            }
        } catch (e: Exception) {
            Log.e("ConfirmationPhoneVM", "Exception during send reset code: ${e.message}", e)
            false
        }
    }
}