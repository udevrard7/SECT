package com.sect.mobile.shared.domain.model

import kotlinx.datetime.Instant

/**
 * SECT Domain — Profile & Settings Models
 *
 * Modèles purs pour : Profil, Notifications, Sécurité, Abonnements, Factures, Apparence.
 */

// ═══════════════════════════════════════════════════════════════
// NOTIFICATION PREFERENCES
// ═══════════════════════════════════════════════════════════════

data class NotificationPreferences(
    val inAppEnabled: Boolean = true,
    val pushEnabled: Boolean = true,
    val emailEnabled: Boolean = true,
    val sseEnabled: Boolean = true,
    val telegramEnabled: Boolean = false,
    val categories: Map<String, Boolean> = mapOf(
        "EXAM_START" to true,
        "EXAM_END" to true,
        "GRADE_PUBLISHED" to true,
        "MESSAGE_RECEIVED" to true,
        "MENTION" to true,
        "SYSTEM_ALERT" to true,
        "PAYMENT_DUE" to true,
        "SUBSCRIPTION_EXPIRY" to true,
    ),
)

data class NotificationChannel(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val description: String,
    val icon: String,
)

// ═══════════════════════════════════════════════════════════════
// SECURITY SETTINGS
// ═══════════════════════════════════════════════════════════════

data class SecuritySettings(
    val biometricEnabled: Boolean = false,
    val twoFactorEnabled: Boolean = false,
    val sessionTimeoutMinutes: Int = 60,
    val requirePasswordForSensitive: Boolean = true,
    val loginAlertsEnabled: Boolean = true,
)

data class ActiveSession(
    val id: String,
    val deviceName: String,
    val deviceType: String, // MOBILE, TABLET, DESKTOP, WEB
    val os: String,
    val browser: String?,
    val ipAddress: String,
    val location: String?, // Ville, Pays
    val lastActiveAt: Instant,
    val isCurrent: Boolean,
    val createdAt: Instant,
)

data class LoginEvent(
    val id: String,
    val timestamp: Instant,
    val deviceName: String,
    val deviceType: String,
    val ipAddress: String,
    val location: String?,
    val success: Boolean,
    val failureReason: String?,
)

// ═══════════════════════════════════════════════════════════════
// SUBSCRIPTIONS (B2C & B2B)
// ═══════════════════════════════════════════════════════════════

data class Subscription(
    val id: String,
    val userId: String,
    val planId: String,
    val plan: SubscriptionPlan,
    val status: SubscriptionStatus,
    val billingCycle: BillingCycle,
    val amount: Double,
    val currency: String = "XOF",
    val startDate: Instant,
    val endDate: Instant?,
    val trialEndDate: Instant?,
    val cancelledAt: Instant?,
    val cancelReason: String?,
    val autoRenew: Boolean = true,
    val paymentMethodId: String?,
    val promoCode: String?,
    val metadata: Map<String, String> = emptyMap(),
)

data class SubscriptionPlan(
    val id: String,
    val name: String,
    val description: String,
    val type: PlanType,
    val billingCycle: BillingCycle,
    val amount: Double,
    val currency: String = "XOF",
    val features: List<String>,
    val maxUsers: Int? = null, // pour B2B
    val isPopular: Boolean = false,
    val badge: String? = null, // "MOST POPULAR", "BEST VALUE"
    val sortOrder: Int = 0,
)

enum class PlanType(val backendValue: String) {
    GRATUIT("GRATUIT"),
    ESSENTIEL("ESSENTIEL"),
    PROFESSIONNEL("PROFESSIONNEL"),
    ENTREPRISE("ENTREPRISE"),
    B2B_INSTITUTIONNEL("B2B_INSTITUTIONNEL"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): PlanType = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

enum class BillingCycle(val backendValue: String) {
    MONTHLY("MONTHLY"),
    YEARLY("YEARLY"),
    ONE_TIME("ONE_TIME"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): BillingCycle = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

enum class SubscriptionStatus(val backendValue: String) {
    ESSAI("ESSAI"),
    ACTIF("ACTIF"),
    SUSPENDU("SUSPENDU"),
    EXPIRE("EXPIRE"),
    RESILIE("RESILIE"),
    EN_ATTENTE_VALIDATION("EN_ATTENTE_VALIDATION"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): SubscriptionStatus = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
    
    val isActive: Boolean
        get() = this == ACTIF || this == ESSAI
    
    val canCancel: Boolean
        get() = this == ACTIF || this == ESSAI
    
    val canRenew: Boolean
        get() = this == EXPIRE || this == RESILIE
}

data class SubscriptionStatusDetail(
    val subscription: Subscription,
    val daysRemaining: Int,
    val isInTrial: Boolean,
    val nextBillingDate: Instant?,
    val nextBillingAmount: Double?,
)

data class PaymentIntent(
    val id: String,
    val subscriptionId: String,
    val amount: Double,
    val currency: String,
    val paymentUrl: String, // GeniusPay redirect URL
    val expiresAt: Instant,
    val status: PaymentStatus,
)

enum class PaymentStatus(val backendValue: String) {
    PENDING("PENDING"),
    PROCESSING("PROCESSING"),
    COMPLETED("COMPLETED"),
    FAILED("FAILED"),
    CANCELLED("CANCELLED"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): PaymentStatus = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

// ═══════════════════════════════════════════════════════════════
// INVOICES
// ══════════════════════════════════════════════════════════════

data class Invoice(
    val id: String,
    val subscriptionId: String,
    val invoiceNumber: String,
    val status: InvoiceStatus,
    val amount: Double,
    val taxAmount: Double,
    val totalAmount: Double,
    val currency: String = "XOF",
    val billingPeriodStart: Instant,
    val billingPeriodEnd: Instant,
    val issuedAt: Instant,
    val dueAt: Instant,
    val paidAt: Instant?,
    val pdfUrl: String?,
    val items: List<InvoiceItem>,
)

data class InvoiceItem(
    val description: String,
    val quantity: Int,
    val unitPrice: Double,
    val totalPrice: Double,
)

enum class InvoiceStatus(val backendValue: String) {
    BROUILLON("BROUILLON"),
    EMISE("EMISE"),
    PAYEE("PAYEE"),
    IMPAYEE("IMPAYEE"),
    ANNULEE("ANNULEE"),
    REMBOURSEE("REMBOURSEE"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): InvoiceStatus = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

// ═══════════════════════════════════════════════════════════════
// APPEARANCE SETTINGS
// ══════════════════════════════════════════════════════════════

data class AppearanceSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val primaryColor: String = "TERRE_CUITE", // TERRE_CUITE, OR_SABLE, VERT_FORET, BLEU_NUIT
    val fontScale: Float = 1.0f, // 0.85 - 1.3
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val language: String = "fr", // fr, en
    val compactMode: Boolean = false,
)

enum class ThemeMode(val backendValue: String) {
    LIGHT("LIGHT"),
    DARK("DARK"),
    SYSTEM("SYSTEM"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): ThemeMode = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}