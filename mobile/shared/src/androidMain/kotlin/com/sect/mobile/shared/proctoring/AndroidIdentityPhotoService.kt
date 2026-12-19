// SECT Mobile — Capture photo d'identité sur Android (CameraX)
package com.sect.mobile.shared.network.upload

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCapture.OutputFileOptions
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.sect.mobile.shared.network.upload.IdentityPhotoResult
import com.sect.mobile.shared.network.upload.IdentityPhotoService
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Implémentation Android du service de capture photo d'identité.
 *
 * Nécessite une [android.app.Activity] avec une [PreviewView] pour l'aperçu caméra.
 * L'Activity doit déclarer la permission CAMERA dans AndroidManifest.xml.
 *
 * @param activity Activity hôte (pour le cycle de vie CameraX et les permissions)
 * @param previewView PreviewView pour l'aperçu caméra (optionnel, peut être null)
 */
class AndroidIdentityPhotoService(
    private val activity: androidx.activity.ComponentActivity,
    private val previewView: androidx.camera.view.PreviewView? = null
) : IdentityPhotoService {

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    override suspend fun captureIdentityPhoto(sessionId: String): IdentityPhotoResult {
        return withContext(executor.asCoroutineDispatcher()) {
            val cameraProvider = ProcessCameraProvider.getInstance(activity).get()

            val imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build()

            // Lier la caméra au cycle de vie de l'activité
            cameraProvider.bindToLifecycle(
                activity,
                androidx.camera.core.CameraSelector.DEFAULT_BACK_CAMERA,
                imageCapture
            )

            previewView?.let { it.bindToLifecycle(activity, cameraProvider) }

            // Créer un fichier temporaire pour la capture
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "identity_${sessionId}_$timestamp.jpg"
            val photoFile = File.createTempFile("identity_", ".jpg", activity.cacheDir)

            // Capturer l'image
            val outputFileOptions = OutputFileOptions.Builder(photoFile).build()
            imageCapture.takePicture(outputFileOptions, executor, object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    // Sauvegardé
                }

                override fun onError(exception: ImageCapture.Exception) {
                    throw RuntimeException("Échec capture photo: ${exception.message}", exception)
                }
            })

            // Lire les bytes du fichier
            val bytes = photoFile.readBytes()
            photoFile.delete()

            IdentityPhotoResult(imageData = bytes, fileName = fileName)
        }
    }
}
