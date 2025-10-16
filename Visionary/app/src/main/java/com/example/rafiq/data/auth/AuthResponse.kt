package com.example.rafiq.data.auth

import com.example.rafiq.data.model.user.UserResponse
import com.google.gson.annotations.SerializedName

data class AuthResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("data")
    val data: OuterData?
)

data class OuterData(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("data")
    val data: AuthData?
)

data class AuthData(
    @SerializedName("token")
    val token: String,
    @SerializedName("user")
    val user: UserResponse
)

data class LoginRequest(
    @SerializedName("phone_number")
    val phone_number: String,
    @SerializedName("password")
    val password: String
)