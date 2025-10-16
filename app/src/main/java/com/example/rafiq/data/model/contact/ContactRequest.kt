package com.example.rafiq.data.model.contact

import com.google.gson.annotations.SerializedName
import com.example.rafiq.data.model.phoneNumber.PhoneNumberRequest

data class ContactRequest(
    @SerializedName("user_id") val user_id: Int,
    val name: String,
    @SerializedName("is_emergency") val is_emergency: Boolean = false,
    val relationship: String,
    val image: String? = null,
    @SerializedName("phone_numbers")val phone_numbers: List<PhoneNumberRequest> = emptyList()
)
