package com.example.rafiq.data.model.user

import com.google.gson.annotations.SerializedName

data class UserResponse(
    val id: Int,
    val name: String?,
    @SerializedName("phone_number") val phoneNumber: String?,
    val age: Int?,
    val mac: String?,
    val image: String?,
    val isnavigate: Boolean?,
    val is_danger: Boolean?
)