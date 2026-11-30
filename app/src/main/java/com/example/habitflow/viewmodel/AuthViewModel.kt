package com.example.habitflow.viewmodel

import androidx.lifecycle.ViewModel
import com.example.habitflow.data.repository.AuthRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _currentUser =
        MutableStateFlow(repository.getCurrentUser())

    val currentUser: StateFlow<FirebaseUser?> = _currentUser

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun register(email: String, password: String) {
        authenticate(
            fallbackMessage = "Registrace se nezdařila."
        ) { callback ->
            repository.register(email, password, callback)
        }
    }

    fun login(email: String, password: String) {
        authenticate(
            fallbackMessage = "Přihlášení se nezdařilo."
        ) { callback ->
            repository.login(email, password, callback)
        }
    }

    private fun authenticate(
        fallbackMessage: String,
        action: ((Result<FirebaseUser>) -> Unit) -> Unit
    ) {
        _error.value = null
        _isLoading.value = true

        action { result ->
            _isLoading.value = false

            result.onSuccess { user ->
                _currentUser.value = user
            }.onFailure { exception ->
                _error.value =
                    exception.message ?: fallbackMessage
            }
        }
    }

    fun logout() {
        repository.logout()
        _currentUser.value = null
        _error.value = null
    }

    fun clearError() {
        _error.value = null
    }
}