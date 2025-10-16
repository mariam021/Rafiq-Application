package com.example.rafiq.data.local.user

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey val id: Int,
    val name: String,
    @ColumnInfo(name = "phone_number") val phoneNumber: String?,
    val age: Int?,
    val mac: String?,
    val image: String?,
    @ColumnInfo(name = "isnavigate") val isnavigate: Boolean?,
    @ColumnInfo(name = "is_danger") val isDanger: Boolean?
)