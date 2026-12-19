package com.sect.mobile.shared.domain.usecase.profile

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.User
import com.sect.mobile.shared.domain.model.Subscription
import com.sect.mobile.shared.domain.model.Invoice
import com.sect.mobile.shared.domain.model.NotificationPreferences
import com.sect.mobile.shared.domain.model.SecuritySettings
import com.sect.mobile.shared.domain.model.ActiveSession
import com.sect.mobile.shared.domain.repository.AuthRepository
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface

/**
 * SECT Domain — Profile & Settings UseCases
 *
 * Gestion complète du profil utilisateur :
 * - Profil (infos, avatar, email, mot de passe)
 * - Paramètres notifications (in-app, SSE, Push, Email, Telegram)
 * - Sécurité (biométrique, sessions actives, 2FA, login history)
 * - Abonnements B2C/B2B (Wave GeniusPay, capitation, factures)
 * - Apparence (thème, langue, accessibilité)
 */

// ═══════════════════════════════════════════════════════════════
// PARAMS
// ═══════════════════════════════════════════════════════════════

data class UpdateProfileParams(
    val name: String? = null,
    val email: String? = null,
    val avatarUrl: String? = null,
    val matricule: String? = null,
)

data class ChangePasswordParams(
    val currentPassword: String,
    val newPassword: String,
)

data class UpdateNotificationPreferencesParams(
    val inAppEnabled: Boolean? = null,
    val pushEnabled: Boolean? = null,
    val emailEnabled: Boolean? = null,
    val sseEnabled: Boolean? = null,
    val telegramEnabled: Boolean? = null,
    val categories: Map<String, Boolean>? = null, // category -> enabled
)

data class UpdateSecuritySettingsParams(
    val biometricEnabled: Boolean? = null,
    val twoFactorEnabled: Boolean? = null,
    val sessionTimeoutMinutes: Int? = null,
)

data class CreateSubscriptionParams(
    val planId: String,
    val paymentMethodId: String?, // pour Wave
    val promoCode: String? = null,
)

data class CancelSubscriptionParams(
    val subscriptionId: String,
    val reason: String? = null,
)

data class DowngradeSubscriptionParams(
    val subscriptionId: String,
)

data class RenewSubscriptionParams(
    val subscriptionId: String,
    val paymentMethodId: String?,
)

data class PayInvoiceParams(
    val invoiceId: String,
    val paymentMethodId: String?,
)

// ═══════════════════════════════════════════════════════════════
// USE CASES — PROFIL
// ═══════════════════════════════════════════════════════════════

class GetCurrentUserUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<NoParams, User>() {
    override suspend fun execute(params: NoParams): Result<User> = safeExecute {
        authRepository.getCurrentUser()
    }
}

class UpdateProfileUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<UpdateProfileParams, User>() {
    override suspend fun execute(params: UpdateProfileParams): Result<User> = safeExecute {
        repository.updateProfile(params)
    }
}

class ChangePasswordUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<ChangePasswordParams, Unit>() {
    override suspend fun execute(params: ChangePasswordParams): Result<Unit> = safeExecute {
        authRepository.changePassword(params.currentPassword, params.newPassword)
    }
}

class UploadAvatarUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, String>() { // base64 -> avatarUrl
    override suspend fun execute(params: String): Result<String> = safeExecute {
        repository.uploadAvatar(params)
    }
}

// ═══════════════════════════════════════════════════════════════
// USE CASES — NOTIFICATIONS
// ═══════════════════════════════════════════════════════════════

class GetNotificationPreferencesUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, NotificationPreferences>() {
    override suspend fun execute(params: NoParams): Result<NotificationPreferences> = safeExecute {
        repository.getNotificationPreferences()
    }
}

class UpdateNotificationPreferencesUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<UpdateNotificationPreferencesParams, NotificationPreferences>() {
    override suspend fun execute(params: UpdateNotificationPreferencesParams): Result<NotificationPreferences> = safeExecute {
        repository.updateNotificationPreferences(params)
    }
}

// ═══════════════════════════════════════════════════════════════
// USE CASES — SÉCURITÉ
// ═══════════════════════════════════════════════════════════════

class GetSecuritySettingsUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, SecuritySettings>() {
    override suspend fun execute(params: NoParams): Result<SecuritySettings> = safeExecute {
        repository.getSecuritySettings()
    }
}

class UpdateSecuritySettingsUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<UpdateSecuritySettingsParams, SecuritySettings>() {
    override suspend fun execute(params: UpdateSecuritySettingsParams): Result<SecuritySettings> = safeExecute {
        repository.updateSecuritySettings(params)
    }
}

class GetActiveSessionsUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, List<ActiveSession>>() {
    override suspend fun execute(params: NoParams): Result<List<ActiveSession>> = safeExecute {
        repository.getActiveSessions()
    }
}

class RevokeSessionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, Unit>() {
    override suspend fun execute(params: String): Result<Unit> = safeExecute {
        repository.revokeSession(params)
    }
}

class RevokeAllSessionsUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, Unit>() {
    override suspend fun execute(params: NoParams): Result<Unit> = safeExecute {
        repository.revokeAllSessions()
    }
}

class GetLoginHistoryUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, List<LoginEvent>>() {
    override suspend fun execute(params: NoParams): Result<List<LoginEvent>> = safeExecute {
        repository.getLoginHistory()
    }
}

// ═══════════════════════════════════════════════════════════════
// USE CASES — ABONNEMENTS B2C / B2B
// ═══════════════════════════════════════════════════════════════

class GetSubscriptionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, Subscription>() {
    override suspend fun execute(params: NoParams): Result<Subscription> = safeExecute {
        repository.getSubscription()
    }
}

class GetPlansUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, List<SubscriptionPlan>>() {
    override suspend fun execute(params: NoParams): Result<List<SubscriptionPlan>> = safeExecute {
        repository.getPlans()
    }
}

class CreateSubscriptionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<CreateSubscriptionParams, Subscription>() {
    override suspend fun execute(params: CreateSubscriptionParams): Result<Subscription> = safeExecute {
        repository.createSubscription(params.planId, params.paymentMethodId, params.promoCode)
    }
}

class CancelSubscriptionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<CancelSubscriptionParams, Unit>() {
    override suspend fun execute(params: CancelSubscriptionParams): Result<Unit> = safeExecute {
        repository.cancelSubscription(params.subscriptionId, params.reason)
    }
}

class DowngradeSubscriptionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<DowngradeSubscriptionParams, Subscription>() {
    override suspend fun execute(params: DowngradeSubscriptionParams): Result<Subscription> = safeExecute {
        repository.downgradeSubscription(params.subscriptionId)
    }
}

class RenewSubscriptionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<RenewSubscriptionParams, Subscription>() {
    override suspend fun execute(params: RenewSubscriptionParams): Result<Subscription> = safeExecute {
        repository.renewSubscription(params.subscriptionId, params.paymentMethodId)
    }
}

class InitiatePaymentUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, PaymentIntent>() { // subscriptionId -> PaymentIntent
    override suspend fun execute(params: String): Result<PaymentIntent> = safeExecute {
        repository.initiatePayment(params)
    }
}

class GetInvoicesUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, List<Invoice>>() {
    override suspend fun execute(params: NoParams): Result<List<Invoice>> = safeExecute {
        repository.getInvoices()
    }
}

class DownloadInvoiceUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, String>() { // invoiceId -> local file path
    override suspend fun execute(params: String): Result<String> = safeExecute {
        repository.downloadInvoice(params)
    }
}

class GetSubscriptionStatusUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, SubscriptionStatus>() {
    override suspend fun execute(params: NoParams): Result<SubscriptionStatus> = safeExecute {
        repository.getSubscriptionStatus()
    }
}

// ═══════════════════════════════════════════════════════════════
// USE CASES — APPARENCE
// ═══════════════════════════════════════════════════════════════

class GetAppearanceSettingsUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, AppearanceSettings>() {
    override suspend fun execute(params: NoParams): Result<AppearanceSettings> = safeExecute {
        repository.getAppearanceSettings()
    }
}

class UpdateAppearanceSettingsUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<AppearanceSettings, AppearanceSettings>() {
    override suspend fun execute(params: AppearanceSettings): Result<AppearanceSettings> = safeExecute {
        repository.updateAppearanceSettings(params)
    }
}