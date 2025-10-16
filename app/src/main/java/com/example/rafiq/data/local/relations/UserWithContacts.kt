package com.example.rafiq.data.local.relations

import androidx.room.Embedded
import androidx.room.Relation
import com.example.rafiq.data.local.contact.Contact
import com.example.rafiq.data.local.user.User

data class UserWithContacts(
    @Embedded val user: User,
    @Relation(
        parentColumn = "id",
        entityColumn = "user_id"
    )
    val contacts: List<Contact>
)