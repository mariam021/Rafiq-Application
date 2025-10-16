package com.example.rafiq.data.model.user

import com.google.gson.annotations.SerializedName

data class UserRequest(
    val name: String,
    val password: String?,
    val age: Int? = null,
    val mac: String? = null,
    @SerializedName("phone_number") val phoneNumber: String? = null,
    val image: String? = null,
    val isnavigate: Boolean? = null,
    val is_danger: Boolean? = null
)
