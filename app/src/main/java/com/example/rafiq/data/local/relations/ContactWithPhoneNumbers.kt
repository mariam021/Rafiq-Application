package com.example.rafiq.data.local.relations

import androidx.room.Embedded
import androidx.room.Relation
import com.example.rafiq.data.local.contact.Contact
import com.example.rafiq.data.local.phoneNumber.PhoneNumber

data class ContactWithPhoneNumbers(
    @Embedded val contact: Contact,
    @Relation(
        parentColumn = "id",
        entityColumn = "contact_id"
    )
    val phoneNumbers: List<PhoneNumber>
)