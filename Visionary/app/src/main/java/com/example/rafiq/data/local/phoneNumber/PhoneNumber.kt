package com.example.rafiq.data.local.phoneNumber

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.rafiq.data.local.contact.Contact

@Entity(
    tableName = "contact_phone_numbers",
    foreignKeys = [
        ForeignKey(
            entity = Contact::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["contact_id", "phone_number"], unique = true)]
)
data class PhoneNumber(
    @PrimaryKey val id: Int,
    @ColumnInfo("contact_id") val contactId: Int,
    @ColumnInfo("phone_number") val phoneNumber: String,
)