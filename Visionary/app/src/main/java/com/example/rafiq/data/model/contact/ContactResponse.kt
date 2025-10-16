package com.example.rafiq.data.model.contact

import com.google.gson.annotations.SerializedName
import com.example.rafiq.data.model.phoneNumber.PhoneNumberResponse

data class ContactResponse(
    val id: Int,
    @SerializedName("user_id") val user_id: Int,
    val name: String,
    @SerializedName("is_emergency") val is_emergency: Boolean,
    val relationship: String,
    val image: String?,
    @SerializedName("phone_numbers") val phone_numbers: List<PhoneNumberResponse> = emptyList()
)