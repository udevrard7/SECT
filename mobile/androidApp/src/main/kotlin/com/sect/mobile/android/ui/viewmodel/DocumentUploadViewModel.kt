// SECT Mobile — DocumentUploadViewModel (upload de cours vers R2, enseignant)
// SECT-MOBILE-PARITY-P0 : POST /api/documents (multipart) — le backend
// uploade vers R2 côté serveur, extrait le texte et notifie les étudiants
// de la filière de l'UE rattachée. Limite : 50 MB.
package com.sect.mobile.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sect.mobile.shared.network.api.DocumentApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Limite miroir du backend (document_handlers.go : 50 MB). */
private const val MAX_UPLOAD_BYTES = 50L * 1024 * 1024

sealed interface DocumentUploadState {
    data object Idle : DocumentUploadState
    data class Uploading(val fileName: String) : DocumentUploadState
    data class Success(val fileName: String, val message: String) : DocumentUploadState
    data class Error(val message: String) : DocumentUploadState
}

class DocumentUploadViewModel(
    private val documentApi: DocumentApi,
) : ViewModel() {

    private val _state = MutableStateFlow<DocumentUploadState>(DocumentUploadState.Idle)
    val state: StateFlow<DocumentUploadState> = _state.asStateFlow()

    fun upload(fileName: String, contentType: String, bytes: ByteArray) {
        if (bytes.size > MAX_UPLOAD_BYTES) {
            _state.value = DocumentUploadState.Error(
                "Fichier trop volumineux (max 50 Mo) : ${(bytes.size / (1024.0 * 1024.0)).toInt()} Mo"
            )
            return
        }
        viewModelScope.launch {
            _state.value = DocumentUploadState.Uploading(fileName)
            try {
                val result = documentApi.uploadDocument(
                    fileName = fileName,
                    contentType = contentType,
                    content = bytes,
                )
                _state.value = DocumentUploadState.Success(
                    fileName = fileName,
                    message = result.message.ifEmpty { "Document publié" },
                )
            } catch (e: Exception) {
                _state.value = DocumentUploadState.Error(
                    e.message ?: "Échec de l'envoi — vérifiez votre connexion et réessayez"
                )
            }
        }
    }

    fun reset() {
        _state.value = DocumentUploadState.Idle
    }

    /** Erreur locale (lecture du fichier impossible) — même affichage qu'une erreur réseau. */
    fun localError(message: String) {
        _state.value = DocumentUploadState.Error(message)
    }
}
