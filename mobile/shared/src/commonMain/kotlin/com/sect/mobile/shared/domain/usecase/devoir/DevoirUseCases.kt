package com.sect.mobile.shared.domain.usecase.devoir

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.Devoir
import com.sect.mobile.shared.domain.model.DevoirListParams
import com.sect.mobile.shared.domain.model.PagedResult
import com.sect.mobile.shared.domain.model.PresignedUrl
import com.sect.mobile.shared.domain.model.Soumission
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface

/**
 * SECT Domain — Devoirs UseCases
 *
 * CRUD complet + soumissions + notation + IA grading.
 */

// ═══════════════════════════════════════════════════════════════
// PARAMS
// ═══════════════════════════════════════════════════════════════

data class ListDevoirsParams(
    val search: String? = null,
    val statut: String? = null,
    val page: Int = 1,
    val limit: Int = 20,
)

data class CreateDevoirParams(
    val titre: String,
    val description: String?,
    val dateDebut: String,      // ISO 8601
    val dateFin: String,        // ISO 8601
    val uniteEnseignementId: String,
    val filiereId: String?,
    val typeDevoir: String = "INDIVIDUEL",  // INDIVIDUEL | GROUPE
    val noteMax: Double = 20.0,
    val consignes: String?,
    val fichiersAutorises: List<String> = emptyList(),  // extensions: pdf,docx,zip...
    val tailleMaxMo: Int = 50,
)

data class UpdateDevoirParams(
    val devoirId: String,
    val titre: String?,
    val description: String?,
    val dateDebut: String?,
    val dateFin: String?,
    val statut: String?,
    val noteMax: Double?,
    val consignes: String?,
)

data class SubmitDevoirParams(
    val devoirId: String,
    val fichierUrl: String,
    val commentaire: String?,
)

data class NoterSoumissionParams(
    val soumissionId: String,
    val note: Double,
    val commentaire: String?,
)

// ═══════════════════════════════════════════════════════════════
// USE CASES
// ═══════════════════════════════════════════════════════════════

class ListDevoirsUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<ListDevoirsParams, PagedResult<Devoir>>() {
    override suspend fun execute(params: ListDevoirsParams): Result<PagedResult<Devoir>> = safeExecute {
        val domainParams = DevoirListParams(
            search = params.search,
            statut = params.statut,
            page = params.page,
            limit = params.limit,
        )
        repository.listDevoirs(domainParams).toPagedResult(params.page, params.limit)
    }
}

class GetDevoirUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, Devoir>() {
    override suspend fun execute(params: String): Result<Devoir> = safeExecute {
        repository.getDevoir(params)
    }
}

class CreateDevoirUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<CreateDevoirParams, Devoir>() {
    override suspend fun execute(params: CreateDevoirParams): Result<Devoir> = safeExecute {
        val input = params.toCreateInput()
        repository.createDevoir(input)
    }
}

class UpdateDevoirUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<UpdateDevoirParams, Devoir>() {
    override suspend fun execute(params: UpdateDevoirParams): Result<Devoir> = safeExecute {
        val input = params.toUpdateInput()
        repository.updateDevoir(params.devoirId, input)
    }
}

class DeleteDevoirUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, Unit>() {
    override suspend fun execute(params: String): Result<Unit> = safeExecute {
        repository.deleteDevoir(params)
    }
}

class GetPresignedUrlUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<Pair<String, String>, PresignedUrl>() {
    override suspend fun execute(params: Pair<String, String>): Result<PresignedUrl> = safeExecute {
        repository.getPresignedUrl(params.first, params.second)
    }
}

class SubmitDevoirUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<SubmitDevoirParams, Soumission>() {
    override suspend fun execute(params: SubmitDevoirParams): Result<Soumission> = safeExecute {
        repository.submitDevoir(params.devoirId, params.fichierUrl, params.commentaire)
    }
}

class ListSoumissionsUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, List<Soumission>>() {
    override suspend fun execute(params: String): Result<List<Soumission>> = safeExecute {
        repository.listSoumissions(params)
    }
}

class NoterSoumissionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoterSoumissionParams, Soumission>() {
    override suspend fun execute(params: NoterSoumissionParams): Result<Soumission> = safeExecute {
        repository.noterSoumission(params.soumissionId, params.note, params.commentaire)
    }
}

class AiGradeSoumissionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, Unit>() {
    override suspend fun execute(params: String): Result<Unit> = safeExecute {
        repository.aiGradeSoumission(params)
    }
}

// ═══════════════════════════════════════════════════════════════
// EXTENSIONS — Conversion
// ═══════════════════════════════════════════════════════════════

import com.sect.mobile.shared.domain.model.CreateDevoirInput
import com.sect.mobile.shared.domain.model.UpdateDevoirInput

fun CreateDevoirParams.toCreateInput(): CreateDevoirInput = CreateDevoirInput(
    titre = titre,
    description = description,
    dateDebut = dateDebut,
    dateFin = dateFin,
    uniteEnseignementId = uniteEnseignementId,
    filiereId = filiereId,
    typeDevoir = com.sect.mobile.shared.domain.model.TypeDevoir.fromBackend(typeDevoir),
    noteMax = noteMax,
    consignes = consignes,
    fichiersAutorises = fichiersAutorises,
    tailleMaxMo = tailleMaxMo,
)

fun UpdateDevoirParams.toUpdateInput(): UpdateDevoirInput = UpdateDevoirInput(
    titre = titre,
    description = description,
    dateDebut = dateDebut,
    dateFin = dateFin,
    statut = statut?.let { com.sect.mobile.shared.domain.model.StatutDevoir.fromBackend(it) },
    noteMax = noteMax,
    consignes = consignes,
)

import com.sect.mobile.shared.domain.model.DevoirListResult

fun DevoirListResult.toPagedResult(page: Int, limit: Int): PagedResult<Devoir> = PagedResult(
    items = devoirs,
    page = page,
    limit = limit,
    total = total ?: devoirs.size,
    totalPages = totalPages ?: (if (limit > 0) ((total ?: devoirs.size + limit - 1) / limit) else 1),
)