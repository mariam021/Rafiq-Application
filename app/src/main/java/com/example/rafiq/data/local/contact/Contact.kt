package com.example.rafiq.data.local.contact

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.rafiq.data.local.user.User

@Entity(
    tableName = "contacts",
    foreignKeys = [
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["user_id"])]
)
data class Contact(
    @PrimaryKey val id: Int,
    @ColumnInfo("user_id") val userId: Int,
    val name: String,
    @ColumnInfo("is_emergency") val isEmergency: Boolean = false,
    val relationship: String,
    val image: String? = null
)