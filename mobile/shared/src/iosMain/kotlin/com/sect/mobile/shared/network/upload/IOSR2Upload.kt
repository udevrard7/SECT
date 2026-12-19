// SECT Mobile — Upload R2 pour iOS (Ktor avec moteur Darwin)
package com.sect.mobile.shared.network.upload

import io.ktor.client.*
import io.ktor.client.engine.darwin.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.client.plugins.logging.*

class IOSR2UploadService : R2UploadService {

    private val client = HttpClient(Darwin) {
        install(Logging) {
            level = LogLevel.NONE
        }
    }

    override suspend fun uploadFile(
        uploadUrl: String,
        fileUrl: String,
        fileName: String,
        content: ByteArray,
        contentType: String
    ): R2UploadResult {
        val response = client.put(uploadUrl) {
            contentType(ContentType.parse(contentType))
            setBody(content)
        }

        if (!response.status.isSuccess()) {
            throw Exception("Échec upload R2 (${response.status.value}): ${response.bodyAsText()}")
        }

        return R2UploadResult(
            fileUrl = fileUrl,
            key = fileName,
            uploadUrl = uploadUrl
        )
    }
}
