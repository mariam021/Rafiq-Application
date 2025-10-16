package com.example.rafiq.data.remote

import com.example.rafiq.data.auth.AuthResponse
import com.example.rafiq.data.auth.LoginRequest
import com.example.rafiq.data.model.ApiResponse
import com.example.rafiq.data.model.contact.ContactRequest
import com.example.rafiq.data.model.contact.ContactResponse
import com.example.rafiq.data.model.image.ImageResponse
import com.example.rafiq.data.model.phoneNumber.PhoneNumberRequest
import com.example.rafiq.data.model.phoneNumber.PhoneNumberResponse
import com.example.rafiq.data.model.user.UserRequest
import com.example.rafiq.data.model.user.UserResponse
import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.*

interface VisionaryServices {
    @POST("users/login")
    suspend fun loginUser(@Body loginRequest: LoginRequest): Response<AuthResponse>

    @POST("users/signup")
    suspend fun registerUser(@Body userRequest: UserRequest): Response<AuthResponse>

    @GET("users/me")
    suspend fun getCurrentUser(
        @Header("Authorization") token: String
    ): Response<ApiResponse<UserResponse>>

    @GET("users/{userId}")
    suspend fun getUser(@Path("userId") userId: Int): Response<UserResponse>

    @PATCH("users/{userId}")
    suspend fun updateUser(
        @Header("Authorization") token: String,
        @Path("userId") userId: Int,
        @Body updateData: Map<String, @JvmSuppressWildcards Any?>
    ): Response<UserResponse>

    @DELETE("users/{id}")
    suspend fun deleteUser(@Header("Authorization") token: String, @Path("id") userId: Int): Response<Unit>

    @POST("auth/send-reset-code")
    suspend fun sendResetCode(@Body request: ResetCodeRequest): Response<ResetCodeResponse>

    @POST("auth/verify-reset-code")
    suspend fun verifyResetCode(@Body request: VerifyCodeRequest): Response<VerifyCodeResponse>

    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Response<ForgotPasswordResponse>

    data class ResetCodeRequest(
        @SerializedName("phone_number") val phoneNumber: String
    )

    @POST("contacts")
    suspend fun createContact(
        @Header("Authorization") token: String,
        @Body contact: ContactRequest
    ): Response<ApiResponse<ContactResponse>>

    @GET("contacts/{contactId}")
    suspend fun getContact(@Path("contactId") contactId: Int): Response<ContactResponse>

    @PUT("contacts/{contactId}")
    suspend fun updateContact(
        @Header("Authorization") token: String,
        @Path("contactId") contactId: Int,
        @Body contact: ContactRequest
    ): Response<ContactResponse>

    @DELETE("contacts/{contactId}")
    suspend fun deleteContact(
        @Header("Authorization") token: String,
        @Path("contactId") contactId: Int
    ): Response<Unit>

    @GET("contacts/users/{userId}")
    suspend fun getContacts(
        @Header("Authorization") token: String,
        @Path("userId") userId: Int
    ): Response<ApiResponse<List<ContactResponse>>>

    @POST("phone-numbers/")
    suspend fun createPhoneNumber(
        @Header("Authorization") authToken: String,
        @Body phoneNumber: PhoneNumberRequest
    ): Response<PhoneNumberResponse>

    @GET("phone-numbers/{phoneId}")
    suspend fun getPhoneNumber(@Path("phoneId") phoneId: Int): Response<PhoneNumberResponse>

    @PUT("phone-numbers/{phoneId}")
    suspend fun updatePhoneNumber(
        @Header("Authorization") token: String,
        @Path("phoneId") phoneId: Int,
        @Body phoneNumber: PhoneNumberRequest
    ): Response<PhoneNumberResponse>

    @DELETE("phone-numbers/{phoneId}")
    suspend fun deletePhoneNumber(
        @Header("Authorization") token: String,
        @Path("phoneId") phoneId: Int
    ): Response<Unit>

    @GET("phone-numbers/contact/{contactId}")
    suspend fun getPhoneNumbersForContact(
        @Header("Authorization") authToken: String,
        @Path("contactId") contactId: Int
    ): Response<ApiResponse<List<PhoneNumberResponse>>>

    @GET("contacts/users/{userId}")
    suspend fun getContactsForUserPaginated(
        @Header("Authorization") authToken: String,
        @Path("userId") userId: Int,
        @Query("page") page: Int
    ): Response<ApiResponse<List<ContactResponse>>>

    @Multipart
    @POST("images/upload")
    suspend fun uploadImage(
        @Header("Authorization") authHeader: String,
        @Part image: MultipartBody.Part
    ): Response<ApiResponse<ImageResponse>>
}

data class ResetCodeResponse(
    val success: Boolean,
    val message: String
)

data class VerifyCodeRequest(
    @SerializedName("phone_number") val phoneNumber: String,
    @SerializedName("code") val code: String
)

data class VerifyCodeResponse(
    val success: Boolean,
    val message: String,
    val data: VerifyCodeData?
)

data class VerifyCodeData(
    val verified: Boolean
)

data class ForgotPasswordRequest(
    @SerializedName("phone_number") val phoneNumber: String,
    @SerializedName("new_password") val newPassword: String
)

data class ForgotPasswordResponse(
    val success: Boolean,
    val message: String
)
