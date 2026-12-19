// SECT Mobile — Service de capture photo d'identité (proctoring)
// Interface commune (KMP). Les implémentations plateforme ouvrent l'appareil photo natif
// (CameraX sur Android, UIImagePickerController sur iOS) et retournent l'image en JPEG.
package com.sect.mobile.shared.network.upload

/**
 * Résultat de capture de photo d'identité.
 *
 * @param imageData Données JPEG de la photo (prêtes à être uploadées vers R2)
 * @param fileName Nom de fichier suggéré (ex: "identity_${sessionId}.jpg")
 */
data class IdentityPhotoResult(
    val imageData: ByteArray,
    val fileName: String
)

/**
 * Service de capture photo d'identité.
 *
 * Les implémentations plateforme doivent :
 * 1. Demander l'autorisation caméra (CAMERA sur Android, NSCameraUsageDescription sur iOS)
 * 2. Ouvrir l'appareil photo natif
 * 3. Retourner les données JPEG capturées
 */
interface IdentityPhotoService {
    /**
     * Capture une photo d'identité via l'appareil photo natif.
     *
     * @param sessionId Identifiant de la session de passation (pour nommer le fichier)
     * @return Résultat contenant les données JPEG et le nom de fichier
     */
    suspend fun captureIdentityPhoto(sessionId: String): IdentityPhotoResult
}
