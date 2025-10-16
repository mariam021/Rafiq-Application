package com.example.rafiq.data.local.contact

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.rafiq.data.local.relations.ContactWithPhoneNumbers
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: Contact): Long

    @Query("SELECT * FROM contacts WHERE id = :contactId")
    suspend fun getContact(contactId: Int): Contact?

    @Query("DELETE FROM contacts WHERE id = :contactId")
    suspend fun deleteContact(contactId: Int): Int

    @Query("DELETE FROM contact_phone_numbers WHERE contact_id = :contactId")
    suspend fun deletePhoneNumbersForContact(contactId: Int): Int

    @Query("DELETE FROM contacts WHERE user_id = :userId")
    suspend fun deleteContactsForUser(userId: Int)

    @Query("""
        UPDATE contacts 
        SET name = :name, 
            is_emergency = :isEmergency, 
            relationship = :relationship, 
            image = :image
        WHERE id = :contactId
    """)
    suspend fun updateContact(
        contactId: Int,
        name: String,
        isEmergency: Boolean,
        relationship: String,
        image: String?
    ): Int

    @Query("SELECT * FROM contacts WHERE user_id = :userId ORDER BY name ASC")
    suspend fun getContactsForUser(userId: Int): List<Contact>

    @Transaction
    @Query("SELECT * FROM contacts WHERE user_id = :userId AND is_emergency = 1")
    suspend fun getEmergencyContacts(userId: Int): List<ContactWithPhoneNumbers>

    @Transaction
    @Query("SELECT * FROM contacts WHERE user_id = :userId")
    fun getContactWithPhoneNumbers(userId: Int): Flow<List<ContactWithPhoneNumbers>>

    @Transaction
    @Query("SELECT * FROM contacts WHERE user_id = :userId")
    suspend fun getContactWithPhoneNumbersSync(userId: Int): List<ContactWithPhoneNumbers>

    @Query("SELECT id FROM contacts WHERE user_id = :userId")
    suspend fun getContactIdsForUser(userId: Int): List<Int>

    @Query("DELETE FROM contacts WHERE user_id = :userId AND id IN (:contactIds)")
    suspend fun deleteContactsForUser(userId: Int, contactIds: List<Int>)

    @Query("DELETE FROM contacts")
    suspend fun deleteAllContacts()

}