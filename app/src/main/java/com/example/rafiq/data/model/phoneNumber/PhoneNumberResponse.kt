package com.example.rafiq.data.model.phoneNumber

import com.google.gson.annotations.SerializedName

data class PhoneNumberResponse(
    val id: Int,
    @SerializedName("contact_id") val contact_id: Int,
    @SerializedName("phone_number") val phone_number: String
)
