package com.example.rafiq.domain.repo.phoneNumber

import com.example.rafiq.data.local.phoneNumber.PhoneNumber
import com.example.rafiq.data.local.phoneNumber.PhoneNumberDao
import com.example.rafiq.data.model.phoneNumber.PhoneNumberRequest
import com.example.rafiq.data.model.phoneNumber.PhoneNumberResponse
import com.example.rafiq.data.remote.VisionaryServices
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhoneNumberRepository @Inject constructor(
    private val apiService: VisionaryServices,
    private val phoneNumberDao: PhoneNumberDao
) {
    suspend fun createPhoneNumber(phoneNumber: PhoneNumberRequest, token: String): Response<PhoneNumberResponse> {
        val response = apiService.createPhoneNumber("Bearer $token", phoneNumber)
        if (response.isSuccessful) {
            response.body()?.let { phoneNumberResponse ->
                phoneNumberDao.insertPhoneNumber(phoneNumberResponse.toEntity())
            }
        }
        return response
    }

    suspend fun getPhoneNumber(phoneId: Int): PhoneNumber? {
        val localPhone = phoneNumberDao.getPhoneNumber(phoneId)
        return localPhone ?: run {
            val response = apiService.getPhoneNumber(phoneId)
            if (response.isSuccessful) {
                response.body()?.let { phoneNumberResponse ->
                    phoneNumberDao.insertPhoneNumber(phoneNumberResponse.toEntity())
                    phoneNumberResponse.toEntity()
                }
            } else {
                null
            }
        }
    }

//    suspend fun updatePhoneNumber(
//        phoneId: Int,
//        phoneNumber: PhoneNumberRequest
//    ): Response<PhoneNumberResponse> {
//        val response = apiService.updatePhoneNumber(phoneId, phoneNumber)
//        if (response.isSuccessful) {
//            response.body()?.let { phoneNumberResponse ->
//                phoneNumberDao.updatePhoneNumber(
//                    phoneId = phoneNumberResponse.id,
//                    phoneNumber = phoneNumberResponse.phone_number
//                )
//            }
//        }
//        return response
//    }

    suspend fun getPhoneNumbersForContact(contactId: Int): List<PhoneNumber> {
        return phoneNumberDao.getPhoneNumbersForContact(contactId)
    }

    private fun PhoneNumberResponse.toEntity(): PhoneNumber {
        return PhoneNumber(
            id = this.id,
            contactId = this.contact_id,
            phoneNumber = this.phone_number,
        )
    }

}