package com.example.rafiq.data.local.phoneNumber

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PhoneNumberDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoneNumber(phoneNumber: PhoneNumber): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoneNumbers(phoneNumbers: List<PhoneNumber>)

    @Query("SELECT * FROM contact_phone_numbers WHERE id = :phoneId")
    suspend fun getPhoneNumber(phoneId: Int): PhoneNumber?

    @Query("DELETE FROM contact_phone_numbers WHERE id = :phoneId")
    suspend fun deletePhoneNumber(phoneId: Int): Int

    @Query("DELETE FROM contact_phone_numbers WHERE contact_id = :contactId")
    suspend fun deletePhoneNumbersForContact(contactId: Int): Int

    @Query("UPDATE contact_phone_numbers SET phone_number = :phoneNumber WHERE id = :phoneId")
    suspend fun updatePhoneNumber(
        phoneId: Int,
        phoneNumber: String
    ): Int

    @Query("SELECT * FROM contact_phone_numbers WHERE contact_id = :contactId")
    suspend fun getPhoneNumbersForContact(contactId: Int): List<PhoneNumber>

    @Query("DELETE FROM contact_phone_numbers WHERE contact_id IN (:contactIds)")
    suspend fun deletePhoneNumbersForContacts(contactIds: List<Int>)

    @Query("DELETE FROM contact_phone_numbers")
    suspend fun deleteAllPhoneNumbers()
}