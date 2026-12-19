package com.sect.mobile.shared.domain.usecase.epreuve

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.Epreuve
import com.sect.mobile.shared.domain.model.EpreuveListParams
import com.sect.mobile.shared.domain.model.EpreuveListResult
import com.sect.mobile.shared.domain.model.PagedResult
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface

/**
 * SECT Domain — Épreuves UseCases
 *
 * CRUD complet + listing paginé avec filtres.
 * Utilisé par TravailViewModel et écrans Épreuves.
 */

// ═══════════════════════════════════════════════════════════════
// PARAMS
// ═══════════════════════════════════════════════════════════════

data class ListEpreuvesParams(
    val search: String? = null,
    val statut: String? = null,
    val filiereId: String? = null,
    val page: Int = 1,
    val limit: Int = 20,
)

data class CreateEpreuveParams(
    val titre: String,
    val description: String?,
    val duree: Int,
    val dateDebut: String,      // ISO 8601
    val dateFin: String,        // ISO 8601
    val uniteEnseignementId: String,
    val filiereId: String?,
    val niveau: String?,
    val sessionExamen: String = "NORMALE",
    val anneeAcademiqueId: String?,
    val melangeQuestions: Boolean = false,
    val melangePropositions: Boolean = false,
    val blocageRetour: Boolean = false,
    val noteTotal: Double? = null,
    val delaiGrace: Int = 0,
    val documentIds: List<String> = emptyList(),
)

data class UpdateEpreuveParams(
    val epreuveId: String,
    val titre: String?,
    val description: String?,
    val duree: Int?,
    val dateDebut: String?,
    val dateFin: String?,
    val statut: String?,
    val melangeQuestions: Boolean?,
    val melangePropositions: Boolean?,
    val blocageRetour: Boolean?,
    val niveau: String?,
    val sessionExamen: String?,
    val anneeAcademiqueId: String?,
    val uniteEnseignementId: String?,
    val filiereId: String?,
    val noteTotal: Double?,
    val delaiGrace: Int?,
    val documentIds: List<String>?,
)

// ═══════════════════════════════════════════════════════════════
// USE CASES
// ═══════════════════════════════════════════════════════════════

/** Liste paginée d'épreuves avec filtres */
class ListEpreuvesUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<ListEpreuvesParams, PagedResult<Epreuve>>() {
    override suspend fun execute(params: ListEpreuvesParams): Result<PagedResult<Epreuve>> = safeExecute {
        val domainParams = EpreuveListParams(
            search = params.search,
            statut = params.statut,
            filiereId = params.filiereId,
            page = params.page,
            limit = params.limit,
        )
        repository.listEpreuves(domainParams).toPagedResult(params.page, params.limit)
    }
}

/** Détail d'une épreuve */
class GetEpreuveUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, Epreuve>() {
    override suspend fun execute(params: String): Result<Epreuve> = safeExecute {
        repository.getEpreuve(params)
    }
}

/** Création d'une épreuve (avec IA optionnelle) */
class CreateEpreuveUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<CreateEpreuveParams, Epreuve>() {
    override suspend fun execute(params: CreateEpreuveParams): Result<Epreuve> = safeExecute {
        val input = params.toCreateInput()
        repository.createEpreuve(input)
    }
}

/** Mise à jour d'une épreuve */
class UpdateEpreuveUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<UpdateEpreuveParams, Epreuve>() {
    override suspend fun execute(params: UpdateEpreuveParams): Result<Epreuve> = safeExecute {
        val input = params.toUpdateInput()
        repository.updateEpreuve(params.epreuveId, input)
    }
}

/** Suppression (soft delete) */
class DeleteEpreuveUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, Unit>() {
    override suspend fun execute(params: String): Result<Unit> = safeExecute {
        repository.deleteEpreuve(params)
    }
}

// ═══════════════════════════════════════════════════════════════
// EXTENSIONS — Conversion params → domain input
// ═══════════════════════════════════════════════════════════════

import com.sect.mobile.shared.domain.model.CreateEpreuveInput

fun CreateEpreuveParams.toCreateInput(): CreateEpreuveInput = CreateEpreuveInput(
    titre = titre,
    description = description,
    duree = duree,
    dateDebut = dateDebut,
    dateFin = dateFin,
    uniteEnseignementId = uniteEnseignementId,
    filiereId = filiereId,
    niveau = niveau,
    sessionExamen = com.sect.mobile.shared.domain.model.SessionExamen.fromBackend(sessionExamen),
    anneeAcademiqueId = anneeAcademiqueId,
    melangeQuestions = melangeQuestions,
    melangePropositions = melangePropositions,
    blocageRetour = blocageRetour,
    noteTotal = noteTotal,
    delaiGrace = delaiGrace,
    documentIds = documentIds,
)

import com.sect.mobile.shared.domain.model.UpdateEpreuveInput

fun UpdateEpreuveParams.toUpdateInput(): UpdateEpreuveInput = UpdateEpreuveInput(
    titre = titre,
    description = description,
    duree = duree,
    dateDebut = dateDebut,
    dateFin = dateFin,
    statut = statut?.let { com.sect.mobile.shared.domain.model.StatutEpreuve.fromBackend(it) },
    melangeQuestions = melangeQuestions,
    melangePropositions = melangePropositions,
    blocageRetour = blocageRetour,
    niveau = niveau,
    sessionExamen = sessionExamen?.let { com.sect.mobile.shared.domain.model.SessionExamen.fromBackend(it) },
    anneeAcademiqueId = anneeAcademiqueId,
    uniteEnseignementId = uniteEnseignementId,
    filiereId = filiereId,
    noteTotal = noteTotal,
    delaiGrace = delaiGrace,
    documentIds = documentIds,
)

// ═══════════════════════════════════════════════════════════════
// PAGED RESULT EXTENSION
// ═══════════════════════════════════════════════════════════════

import com.sect.mobile.shared.domain.model.EpreuveListResult

fun EpreuveListResult.toPagedResult(page: Int, limit: Int): PagedResult<Epreuve> = PagedResult(
    items = epreuves,
    page = page,
    limit = limit,
    total = total ?: epreuves.size,
    totalPages = totalPages ?: (if (limit > 0) ((total ?: epreuves.size + limit - 1) / limit) else 1),
)