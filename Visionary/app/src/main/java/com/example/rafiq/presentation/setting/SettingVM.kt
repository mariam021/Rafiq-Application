package com.example.rafiq.presentation.setting

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rafiq.domain.repo.contact.ContactRepository
import com.example.rafiq.domain.repo.user.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingVM @Inject constructor(
    private val userRepository: UserRepository,
    private val contactRepository: ContactRepository
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _deleteSuccess = MutableStateFlow(false)
    val deleteSuccess: StateFlow<Boolean> = _deleteSuccess.asStateFlow()

    fun deleteAccount() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val userId = userRepository.getCurrentUser()
                val success = userRepository.deleteAccount(userId)
                if (success) {
                    contactRepository.clearLocalData()
                    userRepository.clearLocalUserData()
                    _deleteSuccess.value = true
                }
            } catch (e: Exception) {
                Log.e("SettingVM", "Error deleting account", e)
                _errorMessage.value = e.message ?: "Error deleting account"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    fun clearDeleteSuccess() {
        _deleteSuccess.value = false
    }
}