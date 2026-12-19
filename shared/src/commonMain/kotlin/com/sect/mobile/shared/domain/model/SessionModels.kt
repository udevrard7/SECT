package com.sect.mobile.shared.domain.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * SECT Domain — Session & Passation Models
 */

@Serializable
data class SessionPassation(
    val id: String,
    val epreuveId: String,
    val etudiantId: String,
    val statut: String, // StatutSession
    val dateDebut: String?, // ISO
    val dateFin: String?, // ISO
    val reponses: List<Reponse>,
    val capturedImages: List<Capture> = emptyList(),
    val identityPhotoUrl: String?,
    val startedAt: String?,
    val submittedAt: String?,
    val alertes: Int = 0,
    val penalite: Double = 0.0,
)

@Serializable
data class Reponse(
    val id: String,
    val sessionId: String,
    val questionId: String,
    val contenu: String?, // JSON string or text
    val createdAt: String, // ISO
)

@Serializable
data class Capture(
    val id: String,
    val sessionId: String,
    val etudiantId: String,
    val epreuveId: String,
    val r2Key: String,
    val imageHash: String,
    val fileSize: Long,
    val captureIndex: Int,
    val createdAt: String, // ISO
)

@Serializable
data class IdentityPhoto(
    val id: String,
    val etudiantId: String,
    val epreuveId: String,
    val sessionId: String,
    val r2Key: String,
    val photoType: String, // DEBUT, FIN, VERIFICATION
    val imageHash: String,
    val verifiedAt: String?, // ISO
    val verifiedBy: String?,
    val createdAt: String, // ISO
)

@Serializable
data class SubmitResult(
    val success: Boolean,
    val sessionId: String,
    val score: Double?,
    val message: String?,
    val retryAfterSeconds: Int? = null,
)

@Serializable
data class SessionExamen(val backendValue: String) {
    companion object {
        val NORMALE = SessionExamen("NORMALE")
        val RATTRAPAGE = SessionExamen("RATTRAPAGE")
        val SPECIALE = SessionExamen("SPECIALE")
        val EXCEPTIONNELLE = SessionExamen("EXCEPTIONNELLE")
        val DIFFERE = SessionExamen("DIFFERE")
        
        val allCases = listOf(NORMALE, RATTRAPAGE, SPECIALE, EXCEPTIONNELLE, DIFFERE)
        
        fun fromBackend(value: String): SessionExamen = values().firstOrNull { it.backendValue == value } ?: SessionExamen(value)
    }
    
    val label: String
        get() = when (this) {
            NORMALE -> "Normale"
            RATTRAPAGE -> "Rattrapage"
            SPECIALE -> "Spéciale"
            EXCEPTIONNELLE -> "Exceptionnelle"
            DIFFERE -> "Différée"
            else -> backendValue
        }
}

@Serializable
data class StatutEpreuve(val backendValue: String) {
    companion object {
        val BROUILLON = StatutEpreuve("BROUILLON")
        val PLANIFIEE = StatutEpreuve("PLANIFIEE")
        val EN_COURS = StatutEpreuve("EN_COURS")
        val TERMINEE = StatutEpreuve("TERMINEE")
        val CLOTUREE = StatutEpreuve("CLOTUREE")
        
        val allCases = listOf(BROUILLON, PLANIFIEE, EN_COURS, TERMINEE, CLOTUREE)
        
        fun fromBackend(value: String): StatutEpreuve = values().firstOrNull { it.backendValue == value } ?: StatutEpreuve(value)
    }
    
    val label: String
        get() = when (this) {
            BROUILLON -> "Brouillon"
            PLANIFIEE -> "Planifiée"
            EN_COURS -> "En cours"
            TERMINEE -> "Terminée"
            CLOTUREE -> "Clôturée"
            else -> backendValue
        }
    
    val icon: String
        get() = when (this) {
            BROUILLON -> "edit.fill"
            PLANIFIEE -> "calendar.badge.clock.fill"
            EN_COURS -> "play.circle.fill"
            TERMINEE, CLOTUREE -> "checkmark.circle.fill"
            else -> "questionmark.circle.fill"
        }
    
    val color: String
        get() = when (this) {
            BROUILLON -> "#6B7280"
            PLANIFIEE -> "#3B82F6"
            EN_COURS -> "#F59E0B"
            TERMINEE, CLOTUREE -> "#10B981"
            else -> "#6B7280"
        }
}

@Serializable
data class StatutSession(val backendValue: String) {
    companion object {
        val NON_COMMENCEE = StatutSession("NON_COMMENCEE")
        val EN_COURS = StatutSession("EN_COURS")
        val SOUMISE = StatutSession("SOUMISE")
        val CORRIGEE = StatutSession("CORRIGEE")
        val RETOURNEE = StatutSession("RETOURNEE")
        val ABSENT = StatutSession("ABSENT")
        val NON_SOUMIS = StatutSession("NON_SOUMIS")
        
        val allCases = listOf(NON_COMMENCEE, EN_COURS, SOUMISE, CORRIGEE, RETOURNEE, ABSENT, NON_SOUMIS)
        
        fun fromBackend(value: String): StatutSession = values().firstOrNull { it.backendValue == value } ?: StatutSession(value)
    }
    
    val label: String
        get() = when (this) {
            NON_COMMENCEE -> "Non commencée"
            EN_COURS -> "En cours"
            SOUMISE -> "Soumise"
            CORRIGEE -> "Corrigée"
            RETOURNEE -> "Retournée"
            ABSENT -> "Absent"
            NON_SOUMIS -> "Non soumis"
            else -> backendValue
        }
}

@Serializable
data class SessionSpeciale(
    val id: String,
    val epreuveId: String,
    val type: String, // TypeSessionSpeciale
    val dateDebut: String,
    val dateFin: String,
    val createdAt: String,
)

enum class TypeSessionSpeciale(val backendValue: String) {
    RATTRAPAGE("RATTRAPAGE"),
    EXCEPTIONNELLE("EXCEPTIONNELLE"),
    DIFFERE("DIFFERE"),
    UNKNOWN("UNKNOWN");
    
    companion object {
        fun fromBackend(value: String): TypeSessionSpeciale = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}