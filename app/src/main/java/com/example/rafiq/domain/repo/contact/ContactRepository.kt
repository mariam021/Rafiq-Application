package com.example.rafiq.domain.repo.contact

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.example.rafiq.data.auth.PrefsManager
import com.example.rafiq.data.model.contact.ContactRequest
import com.example.rafiq.data.model.contact.ContactResponse
import com.example.rafiq.data.remote.VisionaryServices
import com.example.rafiq.data.local.VisionaryDatabase
import com.example.rafiq.data.local.contact.Contact
import com.example.rafiq.data.local.contact.ContactDao
import com.example.rafiq.data.local.phoneNumber.PhoneNumber
import com.example.rafiq.data.local.phoneNumber.PhoneNumberDao
import com.example.rafiq.data.local.relations.ContactWithPhoneNumbers
import com.example.rafiq.data.model.phoneNumber.PhoneNumberResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactRepository @Inject constructor(
    private val apiService: VisionaryServices,
    private val contactDao: ContactDao,
    private val phoneNumberDao: PhoneNumberDao,
    private val database: VisionaryDatabase,
    private val prefsManager: PrefsManager
) {
    private val _saveContactResult = MutableStateFlow(false)
    val saveContactResult = _saveContactResult.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.IDLE)
    val syncStatus = _syncStatus.asStateFlow()

    suspend fun syncAllContactsFromApi(userId: Int) {
        _isLoading.value = true
        _syncStatus.value = SyncStatus.SYNCING

        try {
            val token = prefsManager.authToken
            if (token.isNullOrEmpty()) {
                Log.e("ContactRepository", "Auth token is null or empty")
                _syncStatus.value = SyncStatus.ERROR
                return
            }

            val authHeader = "Bearer $token"
            var currentPage = 1
            var hasMorePages = true

            while (hasMorePages) {
                var lastException: Exception? = null
                repeat(3) { attempt ->
                    try {
                        val response = apiService.getContactsForUserPaginated(authHeader, userId, currentPage)
                        Log.d("ContactRepository", "Sync API response page $currentPage: $response")

                        if (response.isSuccessful && response.body() != null) {
                            val apiResponse = response.body()!!
                            if (apiResponse.success && apiResponse.data.isNotEmpty()) {
                                withContext(Dispatchers.IO) {
                                    database.withTransaction {
                                        for (contactResponse in apiResponse.data) {
                                            // Update or insert contact
                                            val contact = Contact(
                                                id = contactResponse.id,
                                                userId = userId,
                                                name = contactResponse.name ?: "",
                                                isEmergency = contactResponse.is_emergency ?: false,
                                                relationship = contactResponse.relationship ?: "",
                                                image = contactResponse.image
                                            )
                                            val rowsUpdated = contactDao.updateContact(
                                                contactId = contact.id,
                                                name = contact.name,
                                                isEmergency = contact.isEmergency,
                                                relationship = contact.relationship,
                                                image = contact.image
                                            )
                                            Log.d("ContactRepository", "Contact update rows: $rowsUpdated for contactId: ${contact.id}")
                                            if (rowsUpdated == 0) {
                                                Log.w("ContactRepository", "No contact updated, inserting new contact")
                                                contactDao.insertContact(contact)
                                                val contactInDb = contactDao.getContact(contact.id)
                                                Log.d("ContactRepository", "Inserted contact: $contactInDb")
                                            }

                                            // Delete existing phone numbers and insert new ones
                                            val deletedRows = phoneNumberDao.deletePhoneNumbersForContact(contact.id)
                                            Log.d("ContactRepository", "Deleted $deletedRows phone numbers for contactId: ${contact.id}")
                                            contactResponse.phone_numbers?.forEach { phone ->
                                                val phoneNumber = PhoneNumber(
                                                    id = phone.id,
                                                    contactId = contact.id,
                                                    phoneNumber = phone.phone_number
                                                )
                                                phoneNumberDao.insertPhoneNumber(phoneNumber)
                                                val phoneInDb = phoneNumberDao.getPhoneNumber(phone.id)
                                                Log.d("ContactRepository", "Inserted phone: $phoneInDb")
                                            }
                                        }
                                    }
                                }

                                val pagination = apiResponse.pagination
                                hasMorePages = pagination != null && currentPage < pagination.pages
                                currentPage++
                                return@repeat // Success, exit retry loop
                            } else {
                                hasMorePages = false
                                return@repeat
                            }
                        } else {
                            throw IOException("Failed to fetch contacts: ${response.errorBody()?.string()}")
                        }
                    } catch (e: Exception) {
                        lastException = e
                        Log.w("ContactRepository", "Retry attempt ${attempt + 1} failed for page $currentPage: ${e.message}")
                        if (attempt < 2) delay(1000L * (attempt + 1)) // Backoff
                    }
                }
                if (lastException != null) {
                    Log.e("ContactRepository", "Failed to sync page $currentPage after retries", lastException)
                    hasMorePages = false
                }
            }

            // Verify database state
            val contactsInDb = contactDao.getContactWithPhoneNumbersSync(userId)
            Log.d("ContactRepository", "Contacts in Room after sync: $contactsInDb")
            _syncStatus.value = SyncStatus.SUCCESS
        } catch (e: Exception) {
            Log.e("ContactRepository", "Sync failed: ${e.message}", e)
            _syncStatus.value = SyncStatus.ERROR
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun saveContact(contactRequest: ContactRequest, context: Context): Boolean {
        _isLoading.value = true
        _saveContactResult.value = false

        try {
            val token = prefsManager.authToken ?: throw IllegalStateException("Auth token is null")
            val authHeader = "Bearer $token"

            // Handle image upload if image is a local URI
            var finalImageUrl: String? = contactRequest.image
            if (contactRequest.image?.startsWith("content://") == true) {
                val imageUri = Uri.parse(contactRequest.image)
                val imagePart = createImagePart(context, imageUri)
                val response = apiService.uploadImage(authHeader, imagePart)
                if (response.isSuccessful && response.body()?.data != null) {
                    finalImageUrl = response.body()!!.data.imageUrl
                } else {
                    throw IOException("Failed to upload image: ${response.errorBody()?.string()}")
                }
            }

            // Create updated contact request with image URL
            val updatedContactRequest = contactRequest.copy(image = finalImageUrl)

            var lastException: Exception? = null
            repeat(3) { attempt ->
                try {
                    val response = apiService.createContact(authHeader, updatedContactRequest)
                    Log.d("ContactRepository", "Save contact API response: $response")
                    if (response.isSuccessful && response.body() != null) {
                        val contactResponse = response.body()!!.data

                        withContext(Dispatchers.IO) {
                            database.withTransaction {
                                val contact = Contact(
                                    id = contactResponse.id,
                                    userId = updatedContactRequest.user_id,
                                    name = contactResponse.name ?: updatedContactRequest.name,
                                    isEmergency = contactResponse.is_emergency ?: updatedContactRequest.is_emergency,
                                    relationship = contactResponse.relationship ?: updatedContactRequest.relationship,
                                    image = contactResponse.image ?: updatedContactRequest.image
                                )
                                contactDao.insertContact(contact)
                                Log.d("ContactRepository", "Inserted contact: $contact")

                                contactResponse.phone_numbers?.forEach { phone ->
                                    val phoneNumber = PhoneNumber(
                                        id = phone.id,
                                        contactId = contact.id,
                                        phoneNumber = phone.phone_number
                                    )
                                    phoneNumberDao.insertPhoneNumber(phoneNumber)
                                    Log.d("ContactRepository", "Inserted phone number: $phoneNumber")
                                }

                                val savedContacts = contactDao.getContactWithPhoneNumbersSync(updatedContactRequest.user_id)
                                Log.d("ContactRepository", "Post-save contacts: $savedContacts")
                            }
                        }
                        _saveContactResult.value = true
                        return true
                    } else {
                        throw IOException("Failed to save contact: ${response.errorBody()?.string()}")
                    }
                } catch (e: Exception) {
                    lastException = e
                    Log.w("ContactRepository", "Retry attempt ${attempt + 1} failed for save contact: ${e.message}")
                    if (attempt < 2) delay(1000L * (attempt + 1)) // Backoff
                }
            }
            throw lastException ?: IOException("Failed to save contact after retries")
        } catch (e: Exception) {
            Log.e("ContactRepository", "Error saving contact: ${e.message}", e)
            return false
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun updateContact(contactId: Int, contactRequest: ContactRequest, context: Context): Response<ContactResponse> {
        _isLoading.value = true
        try {
            val token = prefsManager.authToken ?: throw IllegalStateException("Auth token is null")
            val authHeader = "Bearer $token"

            // Handle image upload if image is a local URI
            var finalImageUrl: String? = contactRequest.image
            if (contactRequest.image?.startsWith("content://") == true) {
                val imageUri = Uri.parse(contactRequest.image)
                val imagePart = createImagePart(context, imageUri)
                val response = apiService.uploadImage(authHeader, imagePart)
                if (response.isSuccessful/* && response.body()?.réussirdata != null*/) {
                    finalImageUrl = response.body()!!.data.imageUrl
                } else {
                    throw IOException("Failed to upload image: ${response.errorBody()?.string()}")
                }
            }

            // Create updated contact request with image URL
            val updatedContactRequest = contactRequest.copy(image = finalImageUrl)

            var lastException: Exception? = null
            var response: Response<ContactResponse>? = null
            repeat(3) { attempt ->
                try {
                    response = apiService.updateContact(authHeader, contactId, updatedContactRequest)
                    Log.d("ContactRepository", "Update contact API response: $response")
                    if (response!!.isSuccessful && response!!.body() != null) {
                        val contactResponse = response!!.body()!!

                        withContext(Dispatchers.IO) {
                            database.withTransaction {
                                val contact = Contact(
                                    id = contactId,
                                    userId = updatedContactRequest.user_id,
                                    name = contactResponse.name ?: updatedContactRequest.name,
                                    isEmergency = updatedContactRequest.is_emergency,
                                    relationship = contactResponse.relationship ?: updatedContactRequest.relationship,
                                    image = contactResponse.image ?: updatedContactRequest.image
                                )
                                val updatedRows = contactDao.updateContact(
                                    contactId = contactId,
                                    name = contact.name,
                                    isEmergency = contact.isEmergency,
                                    relationship = contact.relationship,
                                    image = contact.image
                                )
                                Log.d("ContactRepository", "Contact update rows: $updatedRows for contactId: $contactId")
                                if (updatedRows == 0) {
                                    Log.w("ContactRepository", "No contact updated, inserting new contact")
                                    contactDao.insertContact(contact)
                                    val contactInDb = contactDao.getContact(contactId)
                                    Log.d("ContactRepository", "Inserted contact: $contactInDb")
                                }

                                val deletedRows = phoneNumberDao.deletePhoneNumbersForContact(contactId)
                                Log.d("ContactRepository", "Deleted $deletedRows phone numbers for contactId: $contactId")
                                val phonesToInsert = mutableListOf<PhoneNumber>()
                                contactResponse.phone_numbers?.forEach { phone ->
                                    phonesToInsert.add(
                                        PhoneNumber(
                                            id = phone.id,
                                            contactId = contactId,
                                            phoneNumber = phone.phone_number ?: ""
                                        )
                                    )
                                }
                                if (phonesToInsert.isEmpty() && updatedContactRequest.phone_numbers.isNotEmpty()) {
                                    updatedContactRequest.phone_numbers.forEach { phoneRequest ->
                                        phonesToInsert.add(
                                            PhoneNumber(
                                                id = phoneRequest.id!!,
                                                contactId = contactId,
                                                phoneNumber = phoneRequest.phone_number
                                            )
                                        )
                                    }
                                }
                                if (phonesToInsert.isNotEmpty()) {
                                    phoneNumberDao.insertPhoneNumbers(phonesToInsert)
                                    Log.d("ContactRepository", "Inserted ${phonesToInsert.size} phone numbers")
                                }
                                val verifyNumbers = phoneNumberDao.getPhoneNumbersForContact(contactId)
                                Log.d("ContactRepository", "Verified phone numbers: $verifyNumbers")
                            }
                        }
                        return@repeat
                    } else {
                        throw IOException("Failed to update contact: ${response!!.errorBody()?.string()}")
                    }
                } catch (e: Exception) {
                    lastException = e
                    Log.w("ContactRepository", "Retry attempt ${attempt + 1} failed for update contact: ${e.message}")
                    if (attempt < 2) delay(1000L * (attempt + 1)) // Backoff
                }
            }
            if (response != null && response!!.isSuccessful) {
                return response!!
            }
            throw lastException ?: IOException("Failed to update contact after retries")
        } catch (e: Exception) {
            Log.e("ContactRepository", "Error updating contact: ${e.message}", e)
            throw e
        } finally {
            _isLoading.value = false
        }
    }

    private fun createImagePart(context: Context, uri: Uri): MultipartBody.Part {
        val inputStream = context.contentResolver.openInputStream(uri)
        val byteArray = inputStream?.use { it.readBytes() }
        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        val requestBody = byteArray?.toRequestBody(mimeType.toMediaTypeOrNull())
        val extension = when (mimeType) {
            "image/png" -> ".png"
            "image/jpeg", "image/jpg" -> ".jpg"
            else -> ".jpg"
        }
        return MultipartBody.Part.createFormData("image", "image$extension", requestBody!!)
    }

    suspend fun deleteContact(contactId: Int): Boolean {
        _isLoading.value = true
        try {
            val token = prefsManager.authToken ?: throw IllegalStateException("Auth token is null")
            val authHeader = "Bearer $token"

            var lastException: Exception? = null
            repeat(3) { attempt ->
                try {
                    val response = apiService.deleteContact(authHeader, contactId)
                    Log.d("ContactRepository", "Delete contact API response: $response")
                    if (response.isSuccessful) {
                        withContext(Dispatchers.IO) {
                            database.withTransaction {
                                val phoneRows = phoneNumberDao.deletePhoneNumbersForContact(contactId)
                                val contactRows = contactDao.deleteContact(contactId)
                                Log.d("ContactRepository", "Deleted contactId: $contactId, phone rows: $phoneRows, contact rows: $contactRows")
                            }
                        }
                        return@repeat
                    } else {
                        throw IOException("Failed to delete contact: ${response.errorBody()?.string()}")
                    }
                } catch (e: Exception) {
                    lastException = e
                    Log.w("ContactRepository", "Retry attempt ${attempt + 1} failed for delete contact: ${e.message}")
                    if (attempt < 2) delay(1000L * (attempt + 1)) // Backoff
                }
            }
            if (lastException == null) {
                return true
            }
            throw lastException ?: IOException("Failed to delete contact after retries")
        } catch (e: Exception) {
            Log.e("ContactRepository", "Error deleting contact: ${e.message}", e)
            return false
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun deletePhoneNumber(phoneId: Int): Boolean {
        _isLoading.value = true
        try {
            val token = prefsManager.authToken ?: throw IllegalStateException("Auth token is null")
            val authHeader = "Bearer $token"

            var lastException: Exception? = null
            repeat(3) { attempt ->
                try {
                    val response = apiService.deletePhoneNumber(authHeader, phoneId)
                    Log.d("ContactRepository", "Delete phone number API response: $response")
                    if (response.isSuccessful) {
                        withContext(Dispatchers.IO) {
                            val deletedRows = phoneNumberDao.deletePhoneNumber(phoneId)
                            Log.d("ContactRepository", "Deleted phone number: id=$phoneId, rows=$deletedRows")
                        }
                        return@repeat
                    } else {
                        throw IOException("Failed to delete phone number: ${response.errorBody()?.string()}")
                    }
                } catch (e: Exception) {
                    lastException = e
                    Log.w("ContactRepository", "Retry attempt ${attempt + 1} failed for delete phone: ${e.message}")
                    if (attempt < 2) delay(1000L * (attempt + 1)) // Backoff
                }
            }
            if (lastException == null) {
                return true
            }
            throw lastException ?: IOException("Failed to delete phone number after retries")
        } catch (e: Exception) {
            Log.e("ContactRepository", "Error deleting phone number: ${e.message}", e)
            return false
        } finally {
            _isLoading.value = false
        }
    }

    fun getContactsFromRoom(userId: Int): Flow<List<ContactWithPhoneNumbers>> {
        return contactDao.getContactWithPhoneNumbers(userId)
    }

    suspend fun deleteContactsForUser(userId: Int) {
        withContext(Dispatchers.IO) {
            val rows = contactDao.deleteContactsForUser(userId)
            Log.d("ContactRepository", "Deleted contacts for userId: $userId, rows: $rows")
        }
    }

    fun getContactsFromDb(userId: Int): Flow<List<ContactWithPhoneNumbers>> {
        return contactDao.getContactWithPhoneNumbers(userId)
    }

    private fun ContactResponse.toEntity(userId: Int = 0): Contact {
        return Contact(
            id = this.id,
            userId = this.user_id ?: userId,
            name = this.name ?: "",
            isEmergency = this.is_emergency ?: false,
            relationship = this.relationship ?: "",
            image = this.image
        )
    }

    private fun PhoneNumberResponse.toEntity(contactId: Int): PhoneNumber {
        return PhoneNumber(
            id = this.id,
            contactId = contactId,
            phoneNumber = this.phone_number ?: ""
        )
    }

    fun resetSaveContactResult() {
        _saveContactResult.value = false
    }

    suspend fun clearLocalData() {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val contactRows = contactDao.deleteAllContacts()
                val phoneRows = phoneNumberDao.deleteAllPhoneNumbers()
                Log.d("ContactRepository", "Cleared Room: $contactRows contacts, $phoneRows phone numbers")
            }
        }
    }

    suspend fun getEmergencyContacts(userId: Int): List<ContactWithPhoneNumbers> {
        return withContext(Dispatchers.IO) {
            try {
                contactDao.getEmergencyContacts(userId)
            } catch (e: Exception) {
                Log.e("ContactRepository", "Error fetching emergency contacts: ${e.message}", e)
                emptyList()
            }
        }
    }

    enum class SyncStatus {
        IDLE, SYNCING, SUCCESS, ERROR
    }
}