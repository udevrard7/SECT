// SECT Mobile — Upload R2 pour Android (OkHttp via Ktor)
package com.sect.mobile.shared.network.upload

import io.ktor.client.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.request.*
import io.ktor.client.call.*
import io.ktor.http.*
import io.ktor.client.plugins.logging.*

class AndroidR2UploadService : R2UploadService {

    private val client = HttpClient(OkHttp) {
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
