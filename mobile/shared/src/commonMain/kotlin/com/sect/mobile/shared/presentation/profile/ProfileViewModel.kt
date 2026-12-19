package com.sect.mobile.shared.presentation.profile

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.AppearanceSettings
import com.sect.mobile.shared.domain.model.Invoice
import com.sect.mobile.shared.domain.model.NotificationPreferences
import com.sect.mobile.shared.domain.model.SecuritySettings
import com.sect.mobile.shared.domain.model.Subscription
import com.sect.mobile.shared.domain.model.SubscriptionPlan
import com.sect.mobile.shared.domain.model.SubscriptionStatusDetail
import com.sect.mobile.shared.domain.model.User
import com.sect.mobile.shared.domain.usecase.profile.*
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.base.UiEvent
import com.sect.mobile.shared.presentation.base.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * SECT Profile ViewModel — Gestion complète profil, paramètres, abonnements
 *
 * Sections :
 * - Profil (infos, avatar, email, mot de passe)
 * - Paramètres notifications (multi-canal, catégories)
 * - Sécurité (biométrique, sessions, 2FA, login history)
 * - Abonnements B2C/B2B (plans, paiement Wave, factures, downgrade)
 * - Apparence (thème, langue, accessibilité)
 */

// ═══════════════════════════════════════════════════════════════
// UI STATE & EVENTS
// ═══════════════════════════════════════════════════════════════

sealed interface ProfileUiState {
    data class Loading() : ProfileUiState
    data class Success(
        val user: User,
        val subscription: Subscription?,
        val subscriptionStatus: SubscriptionStatusDetail?,
        val invoices: List<Invoice>,
        val plans: List<SubscriptionPlan>,
        val notificationPrefs: NotificationPreferences?,
        val securitySettings: SecuritySettings?,
        val activeSessions: List<com.sect.mobile.shared.domain.model.ActiveSession>,
        val appearanceSettings: AppearanceSettings?,
    ) : ProfileUiState
    data class Error(val message: String) : ProfileUiState
}

sealed interface ProfileUiEvent : UiEvent {
    data class NavigateToEditProfile : ProfileUiEvent
    data class NavigateToChangePassword : ProfileUiEvent
    data class NavigateToNotificationSettings : ProfileUiEvent
    data class NavigateToSecuritySettings : ProfileUiEvent
    data class NavigateToSubscription : ProfileUiEvent
    data class NavigateToInvoices : ProfileUiEvent
    data class NavigateToAppearance : ProfileUiEvent
    data class NavigateToLoginHistory : ProfileUiEvent
    data class ShowError(val message: String) : ProfileUiEvent
    data class ShowSuccess(val message: String) : ProfileUiEvent
    data class SubscriptionUpdated : ProfileUiEvent
    data class InvoiceDownloaded(val path: String) : ProfileUiEvent
}

// ═══════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════

class ProfileViewModel(
    // Profil
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val updateProfileUseCase: UpdateProfileUseCase,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val uploadAvatarUseCase: UploadAvatarUseCase,
    // Notifications
    private val getNotificationPreferencesUseCase: GetNotificationPreferencesUseCase,
    private val updateNotificationPreferencesUseCase: UpdateNotificationPreferencesUseCase,
    // Sécurité
    private val getSecuritySettingsUseCase: GetSecuritySettingsUseCase,
    private val updateSecuritySettingsUseCase: UpdateSecuritySettingsUseCase,
    private val getActiveSessionsUseCase: GetActiveSessionsUseCase,
    private val revokeSessionUseCase: RevokeSessionUseCase,
    private val revokeAllSessionsUseCase: RevokeAllSessionsUseCase,
    private val getLoginHistoryUseCase: GetLoginHistoryUseCase,
    // Abonnements
    private val getSubscriptionUseCase: GetSubscriptionUseCase,
    private val getSubscriptionStatusUseCase: GetSubscriptionStatusUseCase,
    private val getPlansUseCase: GetPlansUseCase,
    private val createSubscriptionUseCase: CreateSubscriptionUseCase,
    private val cancelSubscriptionUseCase: CancelSubscriptionUseCase,
    private val downgradeSubscriptionUseCase: DowngradeSubscriptionUseCase,
    private val renewSubscriptionUseCase: RenewSubscriptionUseCase,
    private val initiatePaymentUseCase: InitiatePaymentUseCase,
    private val getInvoicesUseCase: GetInvoicesUseCase,
    private val downloadInvoiceUseCase: DownloadInvoiceUseCase,
    // Apparence
    private val getAppearanceSettingsUseCase: GetAppearanceSettingsUseCase,
    private val updateAppearanceSettingsUseCase: UpdateAppearanceSettingsUseCase,
) : BaseViewModel<ProfileUiState, ProfileUiEvent>() {

    private val _user = MutableStateFlow<User?>(null)
    val user: StateFlow<User?> = _user

    private val _subscription = MutableStateFlow<com.sect.mobile.shared.domain.model.Subscription?>(null)
    val subscription: StateFlow<com.sect.mobile.shared.domain.model.Subscription?> = _subscription

    private val _subscriptionStatus = MutableStateFlow<com.sect.mobile.shared.domain.model.SubscriptionStatusDetail?>(null)
    val subscriptionStatus: StateFlow<com.sect.mobile.shared.domain.model.SubscriptionStatusDetail?> = _subscriptionStatus

    private val _invoices = MutableStateFlow<List<Invoice>>(emptyList())
    val invoices: StateFlow<List<Invoice>> = _invoices

    private val _plans = MutableStateFlow<List<SubscriptionPlan>>(emptyList())
    val plans: StateFlow<List<SubscriptionPlan>> = _plans

    private val _notificationPrefs = MutableStateFlow<NotificationPreferences?>(null)
    val notificationPrefs: StateFlow<NotificationPreferences?> = _notificationPrefs

    private val _securitySettings = MutableStateFlow<SecuritySettings?>(null)
    val securitySettings: StateFlow<SecuritySettings?> = _securitySettings

    private val _activeSessions = MutableStateFlow<List<com.sect.mobile.shared.domain.model.ActiveSession>>(emptyList())
    val activeSessions: StateFlow<List<com.sect.mobile.shared.domain.model.ActiveSession>> = _activeSessions

    private val _appearanceSettings = MutableStateFlow<AppearanceSettings?>(null)
    val appearanceSettings: StateFlow<AppearanceSettings?> = _appearanceSettings

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    init {
        loadAll()
    }

    fun loadAll() {
        viewModelScope.launch {
            _isLoading.value = true
            _uiState.value = ProfileUiState.Loading()

            val userResult = getCurrentUserUseCase.execute(NoParams())
            val subResult = getSubscriptionUseCase.execute(NoParams())
            val statusResult = getSubscriptionStatusUseCase.execute(NoParams())
            val invoicesResult = getInvoicesUseCase.execute(NoParams())
            val plansResult = getPlansUseCase.execute(NoParams())
            val notifResult = getNotificationPreferencesUseCase.execute(NoParams())
            val securityResult = getSecuritySettingsUseCase.execute(NoParams())
            val sessionsResult = getActiveSessionsUseCase.execute(NoParams())
            val appearanceResult = getAppearanceSettingsUseCase.execute(NoParams())

            when {
                userResult.isFailure -> { _uiState.value = ProfileUiState.Error(userResult.error.userMessage); return@launch }
                else -> _user.value = userResult.getOrNull()
            }

            _subscription.value = subResult.getOrNull()
            _subscriptionStatus.value = statusResult.getOrNull()
            _invoices.value = invoicesResult.getOrNull() ?: emptyList()
            _plans.value = plansResult.getOrNull() ?: emptyList()
            _notificationPrefs.value = notifResult.getOrNull()
            _securitySettings.value = securityResult.getOrNull()
            _activeSessions.value = sessionsResult.getOrNull() ?: emptyList()
            _appearanceSettings.value = appearanceResult.getOrNull()

            _isLoading.value = false
            updateUI()
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // PROFIL
    // ══════════════════════════════════════════════════════════════

    fun updateProfile(params: com.sect.mobile.shared.domain.usecase.profile.UpdateProfileParams) {
        viewModelScope.launch {
            val result = updateProfileUseCase.execute(params)
            when (result) {
                is Result.Success -> {
                    _user.value = result.value
                    sendEvent(ProfileUiEvent.ShowSuccess("Profil mis à jour"))
                    updateUI()
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun changePassword(current: String, new: String) {
        viewModelScope.launch {
            val result = changePasswordUseCase.execute(ChangePasswordParams(current, new))
            when (result) {
                is Result.Success -> sendEvent(ProfileUiEvent.ShowSuccess("Mot de passe modifié"))
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun uploadAvatar(base64: String) {
        viewModelScope.launch {
            val result = uploadAvatarUseCase.execute(base64)
            when (result) {
                is Result.Success -> {
                    _user.value = _user.value?.copy(image = result.value)
                    sendEvent(ProfileUiEvent.ShowSuccess("Photo mise à jour"))
                    updateUI()
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // NOTIFICATIONS
    // ══════════════════════════════════════════════════════════════

    fun updateNotificationPreferences(params: com.sect.mobile.shared.domain.usecase.profile.UpdateNotificationPreferencesParams) {
        viewModelScope.launch {
            val result = updateNotificationPreferencesUseCase.execute(params)
            when (result) {
                is Result.Success -> {
                    _notificationPrefs.value = result.value
                    sendEvent(ProfileUiEvent.ShowSuccess("Préférences sauvegardées"))
                    updateUI()
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // SÉCURITÉ
    // ══════════════════════════════════════════════════════════════

    fun updateSecuritySettings(params: com.sect.mobile.shared.domain.usecase.profile.UpdateSecuritySettingsParams) {
        viewModelScope.launch {
            val result = updateSecuritySettingsUseCase.execute(params)
            when (result) {
                is Result.Success -> {
                    _securitySettings.value = result.value
                    sendEvent(ProfileUiEvent.ShowSuccess("Paramètres sécurité mis à jour"))
                    updateUI()
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch {
            val result = revokeSessionUseCase.execute(sessionId)
            when (result) {
                is Result.Success -> {
                    _activeSessions.update { it.filter { it.id != sessionId } }
                    sendEvent(ProfileUiEvent.ShowSuccess("Session révoquée"))
                    updateUI()
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun revokeAllSessions() {
        viewModelScope.launch {
            val result = revokeAllSessionsUseCase.execute(NoParams())
            when (result) {
                is Result.Success -> {
                    _activeSessions.value = emptyList()
                    sendEvent(ProfileUiEvent.ShowSuccess("Toutes les sessions révoquées"))
                    updateUI()
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // ABONNEMENTS
    // ══════════════════════════════════════════════════════════════

    fun createSubscription(planId: String, paymentMethodId: String?, promoCode: String?) {
        viewModelScope.launch {
            val result = createSubscriptionUseCase.execute(CreateSubscriptionParams(planId, paymentMethodId, promoCode))
            when (result) {
                is Result.Success -> {
                    _subscription.value = result.value
                    sendEvent(ProfileUiEvent.SubscriptionUpdated)
                    updateUI()
                    // Rediriger vers paiement si besoin
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun cancelSubscription(subscriptionId: String, reason: String?) {
        viewModelScope.launch {
            val result = cancelSubscriptionUseCase.execute(CancelSubscriptionParams(subscriptionId, reason))
            when (result) {
                is Result.Success -> {
                    loadAll()
                    sendEvent(ProfileUiEvent.ShowSuccess("Abonnement annulé"))
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun downgradeSubscription(subscriptionId: String) {
        viewModelScope.launch {
            val result = downgradeSubscriptionUseCase.execute(DowngradeSubscriptionParams(subscriptionId))
            when (result) {
                is Result.Success -> {
                    _subscription.value = result.value
                    sendEvent(ProfileUiEvent.SubscriptionUpdated)
                    updateUI()
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun renewSubscription(subscriptionId: String, paymentMethodId: String?) {
        viewModelScope.launch {
            val result = renewSubscriptionUseCase.execute(RenewSubscriptionParams(subscriptionId, paymentMethodId))
            when (result) {
                is Result.Success -> {
                    _subscription.value = result.value
                    sendEvent(ProfileUiEvent.SubscriptionUpdated)
                    updateUI()
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun initiatePayment(subscriptionId: String) {
        viewModelScope.launch {
            val result = initiatePaymentUseCase.execute(subscriptionId)
            when (result) {
                is Result.Success -> {
                    // Ouvrir URL de paiement (GeniusPay)
                    sendEvent(ProfileUiEvent.NavigateToSubscription) // avec paymentUrl
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun downloadInvoice(invoiceId: String) {
        viewModelScope.launch {
            val result = downloadInvoiceUseCase.execute(invoiceId)
            when (result) {
                is Result.Success -> sendEvent(ProfileUiEvent.InvoiceDownloaded(result.value))
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // APPARENCE
    // ══════════════════════════════════════════════════════════════

    fun updateAppearanceSettings(settings: AppearanceSettings) {
        viewModelScope.launch {
            val result = updateAppearanceSettingsUseCase.execute(settings)
            when (result) {
                is Result.Success -> {
                    _appearanceSettings.value = result.value
                    sendEvent(ProfileUiEvent.ShowSuccess("Apparence mise à jour"))
                    updateUI()
                }
                is Result.Failure -> sendEvent(ProfileUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // NAVIGATION
    // ═══════════════════════════════════════════════════════════════

    fun navigateToEditProfile() = sendEvent(ProfileUiEvent.NavigateToEditProfile)
    fun navigateToChangePassword() = sendEvent(ProfileUiEvent.NavigateToChangePassword)
    fun navigateToNotificationSettings() = sendEvent(ProfileUiEvent.NavigateToNotificationSettings)
    fun navigateToSecuritySettings() = sendEvent(ProfileUiEvent.NavigateToSecuritySettings)
    fun navigateToSubscription() = sendEvent(ProfileUiEvent.NavigateToSubscription)
    fun navigateToInvoices() = sendEvent(ProfileUiEvent.NavigateToInvoices)
    fun navigateToAppearance() = sendEvent(ProfileUiEvent.NavigateToAppearance)
    fun navigateToLoginHistory() = sendEvent(ProfileUiEvent.NavigateToLoginHistory)
}