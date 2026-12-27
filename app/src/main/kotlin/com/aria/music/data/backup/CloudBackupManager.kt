package com.aria.music.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Base64
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Cloud Backup Sync manager (ArchiveTune #37):
 * - SAF folder auto-sync via Android SDK DocumentsContract (zero extra deps; works with
 *   Google Drive, Nextcloud, Dropbox, OneDrive document providers!)
 * - Direct WebDAV / Nextcloud HTTP PUT/GET upload & restore using user credentials.
 */
object CloudBackupManager {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val http = AppProxy.sharedClient

    suspend fun uploadToWebDav(
        url: String,
        username: String,
        password: String,
        jsonBody: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val target = url.trim()
            require(target.startsWith("https://") || target.startsWith("http://")) { "Invalid WebDAV URL" }
            val reqBuilder = Request.Builder()
                .url(target)
                .put(jsonBody.toRequestBody(jsonType))
            if (username.isNotBlank()) {
                val auth = Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                reqBuilder.header("Authorization", "Basic $auth")
            }
            http.newCall(reqBuilder.build()).await().use { r ->
                if (!r.isSuccessful) error("WebDAV PUT failed (HTTP ${r.code})")
            }
        }
    }

    suspend fun downloadFromWebDav(
        url: String,
        username: String,
        password: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val target = url.trim()
            require(target.startsWith("https://") || target.startsWith("http://")) { "Invalid WebDAV URL" }
            val reqBuilder = Request.Builder().url(target).get()
            if (username.isNotBlank()) {
                val auth = Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                reqBuilder.header("Authorization", "Basic $auth")
            }
            http.newCall(reqBuilder.build()).await().use { r ->
                if (!r.isSuccessful) error("WebDAV GET failed (HTTP ${r.code})")
                r.body.string()
            }
        }
    }

    suspend fun writeToSafFolder(
        context: Context,
        treeUri: Uri,
        fileName: String,
        jsonBody: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            // Check if file already exists inside the chosen SAF directory
            var existingUri: Uri? = null
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val proj = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            )
            context.contentResolver.query(childrenUri, proj, null, null, null)?.use { c ->
                val idCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (c.moveToNext()) {
                    if (idCol >= 0 && nameCol >= 0 && c.getString(nameCol) == fileName) {
                        existingUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(idCol))
                        break
                    }
                }
            }
            val targetUri = existingUri ?: DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/json",
                fileName,
            ) ?: error("Could not create backup file in selected folder")
            context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                out.write(jsonBody.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot open output stream")
        }
    }
}
