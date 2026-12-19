package com.sect.mobile.shared.presentation.travail

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.Devoir
import com.sect.mobile.shared.domain.model.Epreuve
import com.sect.mobile.shared.domain.model.PagedResult
import com.sect.mobile.shared.domain.usecase.devoir.*
import com.sect.mobile.shared.domain.usecase.epreuve.*
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.base.UiEvent
import com.sect.mobile.shared.presentation.base.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * SECT Travail ViewModel — Gestion Épreuves + Devoirs (onglet unifié)
 *
 * États par onglet :
 * - Épreuves : liste paginée, filtres, recherche, création
 * - Devoirs : liste paginée, filtres, recherche, création
 *
 * Navigation events vers détails et formulaires.
 */

// ═══════════════════════════════════════════════════════════════
// UI STATE & EVENTS
// ═══════════════════════════════════════════════════════════════

enum class TravailTab { EPREUVES, DEVOIRS }

sealed interface TravailUiState {
    data class EpreuvesState(
        val result: PagedResult<Epreuve>?,
        val isLoading: Boolean,
        val error: String?,
        val filters: EpreuvesFilters,
    ) : TravailUiState

    data class DevoirsState(
        val result: PagedResult<Devoir>?,
        val isLoading: Boolean,
        val error: String?,
        val filters: DevoirsFilters,
    ) : TravailUiState
}

data class EpreuvesFilters(
    val search: String = "",
    val statut: String? = null,
    val filiereId: String? = null,
)

data class DevoirsFilters(
    val search: String = "",
    val statut: String? = null,
)

sealed interface TravailUiEvent : UiEvent {
    data class NavigateToEpreuveDetail(val epreuveId: String) : TravailUiEvent
    data class NavigateToDevoirDetail(val devoirId: String) : TravailUiEvent
    data class NavigateToEpreuveCreate : TravailUiEvent
    data class NavigateToDevoirCreate : TravailUiEvent
    data class ShowError(val message: String) : TravailUiEvent
    data class ShowSuccess(val message: String) : TravailUiEvent
}

// ═══════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════

class TravailViewModel(
    // Épreuves
    private val listEpreuvesUseCase: ListEpreuvesUseCase,
    private val createEpreuveUseCase: CreateEpreuveUseCase,
    // Devoirs
    private val listDevoirsUseCase: ListDevoirsUseCase,
    private val createDevoirUseCase: CreateDevoirUseCase,
) : BaseViewModel<TravailUiState, TravailUiEvent>() {

    private val _selectedTab = MutableStateFlow(TravailTab.EPREUVES)
    val selectedTab: StateFlow<TravailTab> = _selectedTab

    private val _epreuvesFilters = MutableStateFlow(EpreuvesFilters())
    val epreuvesFilters: StateFlow<EpreuvesFilters> = _epreuvesFilters

    private val _devoirsFilters = MutableStateFlow(DevoirsFilters())
    val devoirsFilters: StateFlow<DevoirsFilters> = _devoirsFilters

    init {
        loadEpreuves()
        loadDevoirs()
    }

    fun selectTab(tab: TravailTab) {
        _selectedTab.value = tab
        when (tab) {
            TravailTab.EPREUVES -> if (_epreuvesState.value?.result == null) loadEpreuves()
            TravailTab.DEVOIRS -> if (_devoirsState.value?.result == null) loadDevoirs()
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // ÉPREUVES
    // ═══════════════════════════════════════════════════════════════

    private val _epreuvesState = MutableStateFlow<TravailUiState.EpreuvesState>(
        TravailUiState.EpreuvesState(null, false, null, EpreuvesFilters())
    )
    val epreuvesState: StateFlow<TravailUiState.EpreuvesState> = _epreuvesState

    fun loadEpreuves(page: Int = 1, append: Boolean = false) {
        val filters = _epreuvesFilters.value
        _epreuvesState.update { current ->
            current.copy(isLoading = true, error = null)
        }

        viewModelScope.launch {
            val result = listEpreuvesUseCase.execute(
                com.sect.mobile.shared.domain.usecase.epreuve.ListEpreuvesParams(
                    search = filters.search.ifBlank() { null },
                    statut = filters.statut,
                    filiereId = filters.filiereId,
                    page = page,
                    limit = 20,
                )
            )
            when (result) {
                is Result.Success -> {
                    val newResult = if (append && current.result != null) {
                        current.result!!.copy(
                            items = current.result!!.items + result.value.items,
                            page = result.value.page,
                            hasNextPage = result.value.hasNextPage,
                        )
                    } else {
                        result.value
                    }
                    _epreuvesState.value = TravailUiState.EpreuvesState(newResult, false, null, filters)
                }
                is Result.Failure -> {
                    _epreuvesState.value = TravailUiState.EpreuvesState(current.result, false, result.error.userMessage, filters)
                }
            }
        }
    }

    fun refreshEpreuves() {
        loadEpreuves(page = 1, append = false)
    }

    fun loadMoreEpreuves() {
        _epreuvesState.value.result?.let { result ->
            if (result.hasNextPage) {
                loadEpreuves(page = result.page + 1, append = true)
            }
        }
    }

    fun updateEpreuvesSearch(search: String) {
        _epreuvesFilters.update { it.copy(search = search) }
        loadEpreuves(page = 1)
    }

    fun updateEpreuvesStatut(statut: String?) {
        _epreuvesFilters.update { it.copy(statut = statut) }
        loadEpreuves(page = 1)
    }

    fun updateEpreuvesFiliere(filiereId: String?) {
        _epreuvesFilters.update { it.copy(filiereId = filiereId) }
        loadEpreuves(page = 1)
    }

    fun clearEpreuvesFilters() {
        _epreuvesFilters.value = EpreuvesFilters()
        loadEpreuves(page = 1)
    }

    // ═══════════════════════════════════════════════════════════════
    // DEVOIRS
    // ═══════════════════════════════════════════════════════════════

    private val _devoirsState = MutableStateFlow<TravailUiState.DevoirsState>(
        TravailUiState.DevoirsState(null, false, null, DevoirsFilters())
    )
    val devoirsState: StateFlow<TravailUiState.DevoirsState> = _devoirsState

    fun loadDevoirs(page: Int = 1, append: Boolean = false) {
        val filters = _devoirsFilters.value
        _devoirsState.update { current ->
            current.copy(isLoading = true, error = null)
        }

        viewModelScope.launch {
            val result = listDevoirsUseCase.execute(
                com.sect.mobile.shared.domain.usecase.devoir.ListDevoirsParams(
                    search = filters.search.ifBlank() { null },
                    statut = filters.statut,
                    page = page,
                    limit = 20,
                )
            )
            when (result) {
                is Result.Success -> {
                    val newResult = if (append && current.result != null) {
                        current.result!!.copy(
                            items = current.result!!.items + result.value.items,
                            page = result.value.page,
                            hasNextPage = result.value.hasNextPage,
                        )
                    } else {
                        result.value
                    }
                    _devoirsState.value = TravailUiState.DevoirsState(newResult, false, null, filters)
                }
                is Result.Failure -> {
                    _devoirsState.value = TravailUiState.DevoirsState(current.result, false, result.error.userMessage, filters)
                }
            }
        }
    }

    fun refreshDevoirs() {
        loadDevoirs(page = 1, append = false)
    }

    fun loadMoreDevoirs() {
        _devoirsState.value.result?.let { result ->
            if (result.hasNextPage) {
                loadDevoirs(page = result.page + 1, append = true)
            }
        }
    }

    fun updateDevoirsSearch(search: String) {
        _devoirsFilters.update { it.copy(search = search) }
        loadDevoirs(page = 1)
    }

    fun updateDevoirsStatut(statut: String?) {
        _devoirsFilters.update { it.copy(statut = statut) }
        loadDevoirs(page = 1)
    }

    fun clearDevoirsFilters() {
        _devoirsFilters.value = DevoirsFilters()
        loadDevoirs(page = 1)
    }

    // ═══════════════════════════════════════════════════════════════
    // CRÉATION
    // ═══════════════════════════════════════════════════════════════

    fun createEpreuve(params: com.sect.mobile.shared.domain.usecase.epreuve.CreateEpreuveParams) {
        viewModelScope.launch {
            val result = createEpreuveUseCase.execute(params)
            when (result) {
                is Result.Success -> {
                    sendEvent(TravailUiEvent.ShowSuccess("Épreuve créée avec succès"))
                    refreshEpreuves()
                }
                is Result.Failure -> sendEvent(TravailUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun createDevoir(params: com.sect.mobile.shared.domain.usecase.devoir.CreateDevoirParams) {
        viewModelScope.launch {
            val result = createDevoirUseCase.execute(params)
            when (result) {
                is Result.Success -> {
                    sendEvent(TravailUiEvent.ShowSuccess("Devoir créé avec succès"))
                    refreshDevoirs()
                }
                is Result.Failure -> sendEvent(TravailUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // NAVIGATION
    // ═══════════════════════════════════════════════════════════════

    fun onEpreuveClick(epreuveId: String) {
        sendEvent(TravailUiEvent.NavigateToEpreuveDetail(epreuveId))
    }

    fun onDevoirClick(devoirId: String) {
        sendEvent(TravailUiEvent.NavigateToDevoirDetail(devoirId))
    }

    fun onCreateEpreuveClick() {
        sendEvent(TravailUiEvent.NavigateToEpreuveCreate())
    }

    fun onCreateDevoirClick() {
        sendEvent(TravailUiEvent.NavigateToDevoirCreate())
    }
}