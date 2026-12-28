// SECT Mobile — ProfileViewModel (profil, mot de passe, suppression de compte)
// SECT-ACCOUNT-SELF-DELETE-1 : DELETE /api/users/me — self-service RGPD,
// confirmé par mot de passe ; corbeille 90 jours côté backend.
package com.sect.mobile.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sect.mobile.shared.domain.model.User
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface
import com.sect.mobile.shared.network.api.UserApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** État de la suppression de compte self-service. */
sealed interface AccountDeletionState {
    data object Idle : AccountDeletionState
    data object Deleting : AccountDeletionState
    /** Compte supprimé — l'app doit déconnecter et retourner au login. */
    data object Deleted : AccountDeletionState
    data class Failed(val message: String) : AccountDeletionState
}

class ProfileViewModel(
    private val repository: SECTRepositoryInterface,
    // SECT-ACCOUNT-SELF-DELETE-1 : suppression self-service (DELETE /api/users/me)
    private val userApi: UserApi,
) : ViewModel() {

    private val _user = MutableStateFlow<UiState<User>>(UiState.Loading)
    val user: StateFlow<UiState<User>> = _user.asStateFlow()

    private val _isChangingPassword = MutableStateFlow(false)
    val isChangingPassword: StateFlow<Boolean> = _isChangingPassword.asStateFlow()

    private val _passwordError = MutableStateFlow<String?>(null)
    val passwordError: StateFlow<String?> = _passwordError.asStateFlow()

    private val _passwordSuccess = MutableStateFlow(false)
    val passwordSuccess: StateFlow<Boolean> = _passwordSuccess.asStateFlow()

    // SECT-ACCOUNT-SELF-DELETE-1
    private val _deletion = MutableStateFlow<AccountDeletionState>(AccountDeletionState.Idle)
    val deletion: StateFlow<AccountDeletionState> = _deletion.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        viewModelScope.launch {
            _user.value = UiState.Loading
            try {
                val user = repository.getCurrentUser()
                _user.value = UiState.Success(user)
            } catch (e: Exception) {
                _user.value = UiState.Error(e.message ?: "Erreur")
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String) {
        viewModelScope.launch {
            _isChangingPassword.value = true
            _passwordError.value = null
            _passwordSuccess.value = false
            try {
                repository.changePassword(currentPassword, newPassword)
                _passwordSuccess.value = true
            } catch (e: Exception) {
                _passwordError.value = e.message ?: "Erreur"
            } finally {
                _isChangingPassword.value = false
            }
        }
    }

    /**
     * SECT-ACCOUNT-SELF-DELETE-1 : supprime le compte courant (confirmé par
     * mot de passe). En cas de succès, le backend a déjà révoqué toutes les
     * sessions — l'UI déconnecte et revient au login.
     */
    fun deleteOwnAccount(password: String) {
        if (password.isBlank()) {
            _deletion.value = AccountDeletionState.Failed(
                "Saisissez votre mot de passe pour confirmer la suppression."
            )
            return
        }
        viewModelScope.launch {
            _deletion.value = AccountDeletionState.Deleting
            try {
                userApi.deleteOwnAccount(password)
                _deletion.value = AccountDeletionState.Deleted
            } catch (e: Exception) {
                val message = when {
                    e.message?.contains("401") == true ->
                        "Mot de passe incorrect."
                    e.message?.contains("400") == true ->
                        "Suppression impossible pour ce compte (contactez l'administration)."
                    else -> e.message ?: "Échec de la suppression — réessayez."
                }
                _deletion.value = AccountDeletionState.Failed(message)
            }
        }
    }

    fun dismissDeletion() {
        if (_deletion.value !is AccountDeletionState.Deleted) {
            _deletion.value = AccountDeletionState.Idle
        }
    }

    fun refresh() = loadProfile()
}
