// SECT Mobile — Capture photo d'identité sur iOS (UIImagePickerController)
package com.sect.mobile.shared.network.upload

import platform.UIKit.*
import com.sect.mobile.shared.network.upload.IdentityPhotoResult
import com.sect.mobile.shared.network.upload.IdentityPhotoService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import platform.Foundation.NSData
import platform.Foundation.NSURL

/**
 * Implémentation iOS du service de capture photo d'identité.
 *
 * Nécessite un [UIViewController] pour présenter l'image picker.
 * L'Info.plist doit déclarer NSCameraUsageDescription.
 *
 * @param viewController UIViewController hôte (pour présenter le picker)
 */
class IOSIdentityPhotoService(
    private val viewController: UIViewController
) : IdentityPhotoService {

    override suspend fun captureIdentityPhoto(sessionId: String): IdentityPhotoResult {
        return suspendCancellableCoroutine { continuation ->
            val picker = UIImagePickerController().apply {
                sourceType = UIImagePickerControllerSourceType.Camera
                cameraDevice = UIImagePickerControllerCameraDevice.Rear
                allowsEditing = false
                showsCameraControls = true
            }

            val delegate = object : NSObject(), UIImagePickerControllerDelegate, UINavigationControllerDelegate {
                override fun didFinishPickingMediaWithInfo(
                    picker: UIImagePickerController,
                    info: NSMutableDictionary<UIImagePickerControllerInfoKey, Any?>
                ) {
                    picker.dismissViewControllerAnimated(true, completion = null)

                    val image = info[UIImagePickerControllerInfoKey.OriginalImage] as? UIImage
                        ?: run {
                            continuation.resume(
                                Exception("Aucune image capturée"),
                                null
                            )
                            return@didFinishPickingMediaWithInfo
                        }

                    val imageData = image.jpegData(compressionQuality: 0.8)
                        ?: run {
                            continuation.resume(
                                Exception("Impossible d'encoder l'image en JPEG"),
                                null
                            )
                            return@didFinishPickingMediaWithInfo
                    }

                    val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.getDefault())
                        .format(java.util.Date())
                    val fileName = "identity_${sessionId}_$timestamp.jpg"

                    continuation.resume(
                        null,
                        IdentityPhotoResult(
                            imageData = imageData.toByteArray(),
                            fileName = fileName
                        )
                    )
                }

                override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
                    picker.dismissViewControllerAnimated(true, completion = null)
                    continuation.resume(
                        Exception("Capture annulée par l'utilisateur"),
                        null
                    )
                }
            }

            picker.delegate = delegate
            viewController.presentViewController(picker, true, null)
        }
    }

    // Helper pour convertir NSData en ByteArray
    private fun NSData.toByteArray(): ByteArray {
        val length = this.length.toInt()
        val bytes = ByteArray(length)
        this.getBytes(bytes, length: length)
        return bytes
    }
}
