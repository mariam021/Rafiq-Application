package com.example.rafiq.presentation.contacts

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rafiq.data.auth.PrefsManager
import com.example.rafiq.data.local.relations.ContactWithPhoneNumbers
import com.example.rafiq.data.model.contact.ContactRequest
import com.example.rafiq.domain.repo.contact.ContactRepository
import com.example.rafiq.domain.repo.user.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ContactsVM @Inject constructor(
    private val contactRepository: ContactRepository,
    private val userRepository: UserRepository,
    private val prefsManager: PrefsManager
) : ViewModel() {

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _contacts = MutableStateFlow<List<ContactWithPhoneNumbers>>(emptyList())
    val contacts: StateFlow<List<ContactWithPhoneNumbers>> = _contacts.asStateFlow()

    private val _saveContactState = MutableStateFlow<SaveContactState>(SaveContactState.Idle)
    val saveContactState: StateFlow<SaveContactState> = _saveContactState.asStateFlow()

    private val _updateContactState = MutableStateFlow<UpdateContactState>(UpdateContactState.Idle)
    val updateContactState: StateFlow<UpdateContactState> = _updateContactState.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val syncStatus = contactRepository.syncStatus

    private val _isListEmpty = MutableStateFlow(true)
    val isListEmpty: StateFlow<Boolean> = _isListEmpty.asStateFlow()

    private var lastUpdateTime: Long = 0L

    init {
        viewModelScope.launch {
            try {
                val userId = userRepository.getCurrentUser()
                loadContacts(userId)
            } catch (e: IllegalStateException) {
                Log.e("ContactsVM", "No user logged in", e)
                _errorMessage.value = "No user logged in"
            }
        }
    }

    private fun isRecentlySynced(): Boolean {
        val lastSyncTime = prefsManager.lastSyncTime ?: 0L
        val currentTime = System.currentTimeMillis()
        return (currentTime - lastSyncTime) < 5 * 60 * 1000
    }

    private fun shouldSkipSync(): Boolean {
        val currentTime = System.currentTimeMillis()
        return (currentTime - lastUpdateTime) < 10 * 1000
    }

    fun loadContacts(userId: Int) {
        viewModelScope.launch {
            _errorMessage.value = null
            _isLoading.value = true
            _contacts.value = emptyList()

            contactRepository.getContactsFromRoom(userId)
                .catch { e ->
                    _errorMessage.value = "Error loading contacts: ${e.message}"
                    _isLoading.value = false
                }
                .collect { contacts ->
                    val shouldShowNewTop = prefsManager.getAddNewToTopPref()
                    _contacts.value = if (shouldShowNewTop) {
                        contacts.sortedByDescending { it.contact.id }
                    } else {
                        contacts
                    }
                    _isListEmpty.value = contacts.isEmpty()
                    _isLoading.value = false
                }

            if (!isRecentlySynced() && !shouldSkipSync()) {
                try {
                    contactRepository.syncAllContactsFromApi(userId)
                    prefsManager.lastSyncTime = System.currentTimeMillis()
                } catch (e: Exception) {
                    Log.e("ContactsVM", "Error syncing contacts", e)
                }
            }
        }
    }

    fun saveContact(contactRequest: ContactRequest, context: Context) {
        viewModelScope.launch {
            _saveContactState.value = SaveContactState.Loading
            _isLoading.value = true
            try {
                val success = contactRepository.saveContact(contactRequest, context)
                if (success) {
                    lastUpdateTime = System.currentTimeMillis()
                    loadContacts(contactRequest.user_id)
                    _saveContactState.value = SaveContactState.Success
                } else {
                    _saveContactState.value = SaveContactState.Error("Failed to save contact")
                }
            } catch (e: Exception) {
                Log.e("ContactsVM", "Error saving contact: ${e.message}", e)
                _saveContactState.value = SaveContactState.Error(e.message ?: "Unknown error")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateContact(contactId: Int, contactRequest: ContactRequest, context: Context) {
        viewModelScope.launch {
            _updateContactState.value = UpdateContactState.Loading
            _isLoading.value = true
            try {
                val response = contactRepository.updateContact(contactId, contactRequest, context)
                if (response.isSuccessful) {
                    lastUpdateTime = System.currentTimeMillis()
                    _contacts.value = emptyList() // Force reset
                    loadContacts(contactRequest.user_id)
                    _updateContactState.value = UpdateContactState.Success
                } else {
                    _updateContactState.value = UpdateContactState.Error("Failed to update contact")
                }
            } catch (e: Exception) {
                Log.e("ContactsVM", "Error updating contact: ${e.message}", e)
                _updateContactState.value = UpdateContactState.Error(e.message ?: "Unknown error")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun deleteContact(contactId: Int, userId: Int) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val success = contactRepository.deleteContact(contactId)
                if (success) {
                    lastUpdateTime = System.currentTimeMillis()
                    _contacts.value = emptyList() // Force reset
                    loadContacts(userId)
                } else {
                    _errorMessage.value = "Failed to delete contact"
                }
            } catch (e: Exception) {
                Log.e("ContactsVM", "Error deleting contact: ${e.message}", e)
                _errorMessage.value = "Error deleting contact: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearSaveContactState() {
        _saveContactState.value = SaveContactState.Idle
    }

    fun clearUpdateContactState() {
        _updateContactState.value = UpdateContactState.Idle
    }

    fun getCurrentUserId(): Int {
        return prefsManager.userId
    }

    fun clearLocalData() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _contacts.value = emptyList()
                _isListEmpty.value = true
            } catch (e: Exception) {
                Log.e("ContactsVM", "Error clearing local data: ${e.message}", e)
                _errorMessage.value = "Error clearing data: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun toggleNavigate(isNavigate: Boolean) {
        viewModelScope.launch {
            Log.d("ContactsVM", "Toggling navigate state to: $isNavigate")

            val userId = prefsManager.userId
            if (userId == -1) {
                _errorMessage.value = "No user logged in"
                return@launch
            }

            try {
                // Use the syncNavigateState method to update both local and remote state
                val result = userRepository.syncNavigateState(userId, isNavigate)

                result.onSuccess {
                    Log.d("ContactsVM", "Successfully toggled navigate state to: $isNavigate")
                }.onFailure { error ->
                    Log.e("ContactsVM", "Failed to toggle navigate state: ${error.message}")
                    _errorMessage.value = "Failed to update navigation state: ${error.message}"
                }
            } catch (e: Exception) {
                Log.e("ContactsVM", "Error toggling navigate state", e)
                _errorMessage.value = "Error toggling navigate state: ${e.message}"
            }
        }
    }

    suspend fun getEmergencyContacts(userId: Int): List<ContactWithPhoneNumbers> {
        return contactRepository.getEmergencyContacts(userId)
    }

    sealed class SaveContactState {
        object Idle : SaveContactState()
        object Loading : SaveContactState()
        object Success : SaveContactState()
        data class Error(val message: String) : SaveContactState()
    }

    sealed class UpdateContactState {
        object Idle : UpdateContactState()
        object Loading : UpdateContactState()
        object Success : UpdateContactState()
        data class Error(val message: String) : UpdateContactState()
    }
}