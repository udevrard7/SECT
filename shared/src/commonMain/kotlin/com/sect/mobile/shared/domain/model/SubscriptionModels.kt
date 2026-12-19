package com.sect.mobile.shared.domain.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * SECT Domain — Subscription & Billing Models
 */

@Serializable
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
) {
    val isActive: Boolean
        get() = status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.TRIAL
    
    val canCancel: Boolean
        get() = status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.TRIAL
    
    val canRenew: Boolean
        get() = status == SubscriptionStatus.EXPIRED || status == SubscriptionStatus.CANCELLED
}

@Serializable
data class SubscriptionPlan(
    val id: String,
    val name: String,
    val description: String,
    val type: PlanType,
    val billingCycle: BillingCycle,
    val amount: Double,
    val currency: String = "XOF",
    val features: List<String>,
    val maxUsers: Int? = null,
    val isPopular: Boolean = false,
    val badge: String? = null,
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
    
    val icon: String
        get() = when (this) {
            GRATUIT -> "school.fill"
            ESSENTIEL -> "workspace_premium.fill"
            PROFESSIONNEL -> "business.fill"
            ENTREPRISE -> "building.2.fill"
            B2B_INSTITUTIONNEL -> "building.columns.fill"
            else -> "creditcard.fill"
        }
    
    val label: String
        get() = when (this) {
            GRATUIT -> "Gratuit"
            ESSENTIEL -> "Essentiel"
            PROFESSIONNEL -> "Professionnel"
            ENTREPRISE -> "Entreprise"
            B2B_INSTITUTIONNEL -> "Institutionnel"
            else -> backendValue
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
    
    val label: String
        get() = when (this) {
            MONTHLY -> "Mensuel"
            YEARLY -> "Annuel"
            ONE_TIME -> "Unique"
            else -> backendValue
        }
}

enum class SubscriptionStatus(val backendValue: String) {
    TRIAL("ESSAI"),
    ACTIVE("ACTIF"),
    SUSPENDED("SUSPENDU"),
    EXPIRED("EXPIRE"),
    CANCELLED("RESILIE"),
    PENDING_VALIDATION("EN_ATTENTE_VALIDATION"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): SubscriptionStatus = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
    
    val isActive: Boolean
        get() = this == ACTIVE || this == TRIAL
    
    val canCancel: Boolean
        get() = this == ACTIVE || this == TRIAL
    
    val canRenew: Boolean
        get() = this == EXPIRED || this == CANCELLED
}

@Serializable
data class SubscriptionStatusDetail(
    val subscription: Subscription,
    val daysRemaining: Int,
    val isInTrial: Boolean,
    val nextBillingDate: Instant?,
    val nextBillingAmount: Double?,
)

@Serializable
data class PaymentIntent(
    val id: String,
    val subscriptionId: String,
    val amount: Double,
    val currency: String,
    val paymentUrl: String,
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

@Serializable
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

@Serializable
data class InvoiceItem(
    val description: String,
    val quantity: Int,
    val unitPrice: Double,
    val totalPrice: Double,
)

enum class InvoiceStatus(val backendValue: String) {
    DRAFT("BROUILLON"),
    ISSUED("EMISE"),
    PAID("PAYEE"),
    UNPAID("IMPAYEE"),
    CANCELLED("ANNULEE"),
    REFUNDED("REMBOURSEE"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): InvoiceStatus = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
    
    val label: String
        get() = when (this) {
            DRAFT -> "Brouillon"
            ISSUED -> "Émise"
            PAID -> "Payée"
            UNPAID -> "Impayée"
            CANCELLED -> "Annulée"
            REFUNDED -> "Remboursée"
            else -> backendValue
        }
}