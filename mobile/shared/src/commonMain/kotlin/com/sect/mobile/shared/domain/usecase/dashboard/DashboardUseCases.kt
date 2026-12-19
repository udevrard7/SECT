package com.sect.mobile.shared.domain.usecase.dashboard

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.EtudiantStats
import com.sect.mobile.shared.domain.model.EnseignantStats
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface

/**
 * SECT Domain — Dashboard UseCases
 *
 * Stats temps réel pour chaque rôle.
 * Appelés au démarrage + pull-to-refresh.
 */

// ═══════════════════════════════════════════════════════════════
// ÉTUDIANT STATS
// ═══════════════════════════════════════════════════════════════

class GetStatsEtudiantUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, EtudiantStats>() {
    override suspend fun execute(params: NoParams): Result<EtudiantStats> = safeExecute {
        repository.getStatsEtudiant()
    }
}

// ═══════════════════════════════════════════════════════════════
// ENSEIGNANT STATS
// ═══════════════════════════════════════════════════════════════

class GetStatsEnseignantUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, EnseignantStats>() {
    override suspend fun execute(params: NoParams): Result<EnseignantStats> = safeExecute {
        repository.getStatsEnseignant()
    }
}