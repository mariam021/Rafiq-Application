package com.example.rafiq.data.local.relations

import androidx.room.Embedded
import androidx.room.Relation
import com.example.rafiq.data.local.contact.Contact
import com.example.rafiq.data.local.user.User

data class UserWithContactsAndPhoneNumbers(
    @Embedded val user: User,
    @Relation(
        entity = Contact::class,
        parentColumn = "id",
        entityColumn = "user_id"
    )
    val contactsWithPhoneNumbers: List<ContactWithPhoneNumbers>
)