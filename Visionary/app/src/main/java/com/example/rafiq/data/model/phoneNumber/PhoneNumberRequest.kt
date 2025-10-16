package com.example.rafiq.data.model.phoneNumber

import com.google.gson.annotations.SerializedName

data class PhoneNumberRequest(
    val id: Int? = null,
    @SerializedName("contact_id") val contact_id: Int? = null,
    @SerializedName("phone_number") val phone_number: String
)