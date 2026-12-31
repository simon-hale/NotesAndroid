package com.notes.notes.data

import com.notes.notes.BuildConfig
import com.notes.notes.core.AppLanguage
import com.notes.notes.core.DirectoryEntry
import com.notes.notes.core.DiskLocation
import com.notes.notes.core.FileEntry
import com.notes.notes.core.PathSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

data class DirectoryListing(
    val directories: List<DirectoryEntry>,
    val files: List<FileEntry>,
    val paths: List<PathSegment> = emptyList(),
) {
    fun matchesLocation(parent: Long, target: DiskLocation): Boolean {
        return if (target.directory) {
            paths.lastOrNull()?.id == target.id && paths.getOrNull(paths.lastIndex - 1)?.id == parent
        } else {
            paths.lastOrNull()?.id == parent && files.any { it.id == target.id }
        }
    }
}

internal data class FileHit(
    val id: Long,
    val name: String,
    val revision: String,
    val parentId: Long?,
    val path: String,
    val originalPath: String,
    val deletedAt: String,
    val fuzzy: Boolean,
    val directory: Boolean,
) {
    val key get() = if (directory) "directory-$id" else "file-$id"
}

internal data class FilePage(val items: List<FileHit>, val next: String)
internal data class TrashSummary(val snapshot: String, val count: Int)
internal data class RestoredFile(val parentId: Long, val name: String)

data class RootDirectoryResult(
    val rootId: Long,
    val listing: DirectoryListing,
)

data class FilePreviewDescriptor(
    val url: String,
    val type: String,
)

data class DownloadedTextPreview(
    val text: String,
    val truncated: Boolean,
)

class DownloadSizeLimitExceededException(
    val maxBytes: Long,
) : Exception(
    "Download exceeds preview limit: $maxBytes bytes"
)

data class OssStsToken(
    val overwriteSameName: Boolean,
    val region: String,
    val bucket: String,
    val accessKeyId: String,
    val accessKeySecret: String,
    val securityToken: String,
    val objectKey: String,
    /** Expiration as Unix epoch seconds, or 0 when the backend did not report a parsable one. */
    val expiration: Long,
) {
    val hasCredentials: Boolean
        get() = accessKeyId.isNotBlank() && accessKeySecret.isNotBlank() && securityToken.isNotBlank()
}

/**
 * A live download response.
 *
 * The presigned URL that produced it is never kept: [close] only releases the connection, and the
 * caller must ask the backend for a new URL before every resume.
 */
class DownloadStreamResponse(
    val statusCode: Int,
    val etag: String,
    val contentLength: Long,
    val inputStream: InputStream,
    private val connection: HttpURLConnection,
) {
    fun close() {
        runCatching { inputStream.close() }
        connection.disconnect()
    }
}

sealed class NotesServiceException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    data object MissingBaseUrl : NotesServiceException("BASE_URL is missing")
    data class Http(val statusCode: Int, val responseBody: String) :
        NotesServiceException("HTTP $statusCode")

    data class Business(val errorMessage: String) : NotesServiceException(errorMessage)
    data class Parse(val raw: String, val reason: Throwable? = null) : NotesServiceException("Parse failed", reason)
}

class NotesBackendService {

    private val baseUrl: String
        get() = BuildConfig.NOTES_BASE_URL.trim().removeSuffix("/")

    suspend fun login(username: String, password: String): String {
        val json = requestJson(
            path = "/api/user/token/",
            method = "POST",
            form = mapOf(
                "username" to username,
                "password" to password,
            ),
        )
        ensureBusinessSuccess(json)
        return json.optString("token")
    }

    suspend fun autoLogin(accessToken: String) {
        val json = requestJson(
            path = "/api/user/auto-login/",
            method = "POST",
            bearerToken = accessToken,
        )
        ensureBusinessSuccess(json)
    }

    suspend fun logout(accessToken: String) {
        ensureBusinessSuccess(requestJson("/api/user/logout/", "POST", bearerToken = accessToken))
    }

    suspend fun logoutAll(accessToken: String) {
        val json = requestJson(
            path = "/api/user/logout-all/",
            method = "POST",
            bearerToken = accessToken,
        )
        ensureBusinessSuccess(json)
    }

    suspend fun register(
        username: String,
        password: String,
        confirmedPassword: String,
        language: AppLanguage,
    ) {
        val json = requestJson(
            path = "/api/user/register/",
            method = "POST",
            form = mapOf(
                "username" to username,
                "password" to password,
                "confirmedPassword" to confirmedPassword,
                "language" to language.code,
            ),
        )
        ensureBusinessSuccess(json)
    }

    suspend fun changePassword(
        accessToken: String,
        curPassword: String,
        password: String,
        confirmedPassword: String,
        language: AppLanguage,
    ) {
        val json = requestJson(
            path = "/api/user/update/password/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "cur_password" to curPassword,
                "password" to password,
                "confirmedPassword" to confirmedPassword,
                "language" to language.code,
            ),
        )
        ensureBusinessSuccess(json)
    }

    suspend fun deleteAccount(accessToken: String, curPassword: String, language: AppLanguage) {
        val json = requestJson(
            path = "/api/user/delete/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "cur_password" to curPassword,
                "language" to language.code,
            ),
        )
        val message = json.optString("error_message")
        if (message != "success" && message != "该用户已被删除") {
            throw NotesServiceException.Business(message.ifBlank { "Unknown error" })
        }
    }

    suspend fun loadRoot(accessToken: String, language: AppLanguage): RootDirectoryResult {
        val json = requestJson(
            path = "/api/directory/init/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "language" to language.code,
            ),
        )
        ensureBusinessSuccess(json)
        return RootDirectoryResult(
            rootId = json.optLongFlexible("root_id"),
            listing = json.toDirectoryListing(),
        )
    }

    suspend fun loadDirectory(accessToken: String, parentId: Long, language: AppLanguage): DirectoryListing {
        val json = requestJson(
            path = "/api/directory/id/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "parent_id" to parentId.toString(),
                "language" to language.code,
            ),
        )
        ensureBusinessSuccess(json)
        return json.toDirectoryListing()
    }

    suspend fun createDirectory(
        accessToken: String,
        parentId: Long,
        name: String,
        language: AppLanguage,
    ) {
        val json = requestJson(
            path = "/api/directory/create/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "name" to name,
                "parent_id" to parentId.toString(),
                "language" to language.code,
            ),
        )
        ensureBusinessSuccess(json)
    }

    suspend fun renameDirectory(accessToken: String, directoryId: Long, name: String, language: AppLanguage) {
        val json = requestJson(
            path = "/api/directory/modify/name/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "id" to directoryId.toString(),
                "name" to name,
                "language" to language.code,
            ),
        )
        ensureBusinessSuccess(json)
    }

    suspend fun renameFile(
        accessToken: String,
        parentId: Long,
        fileId: Long,
        revision: String,
        newName: String,
        language: AppLanguage,
    ): String? {
        val json = requestJson(
            path = "/api/file/modify/name/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "parentId" to parentId.toString(),
                "fileId" to fileId.toString(),
                "revision" to revision,
                "filenameNew" to newName,
                "language" to language.code,
            ),
        )
        return when (val message = json.optString("error_message")) {
            "success" -> null
            "success_oss_error" -> {
                json.optString("warning_message").takeIf { it.isNotBlank() }
            }
            else -> {
                throw NotesServiceException.Business(
                    message.ifBlank { "Unknown error" }
                )
            }
        }
    }

    suspend fun deleteDirectory(accessToken: String, directoryId: Long, language: AppLanguage) {
        val json = requestJson(
            path = "/api/directory/delete/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "id" to directoryId.toString(),
                "language" to language.code,
            ),
        )
        ensureBusinessSuccess(json)
    }

    private suspend fun fileAction(
        path: String, token: String, id: Long, revision: String, language: AppLanguage,
    ): JSONObject = requestJson(
        path = path, method = "POST", bearerToken = token,
        form = mapOf("id" to id.toString(), "revision" to revision, "language" to language.code),
    ).also { ensureBusinessSuccess(it) }

    internal suspend fun moveToTrash(token: String, files: List<FileEntry>, language: AppLanguage) {
        if (files.size == 1) {
            val file = files.single()
            fileAction("/api/file/trash/", token, file.id, file.revision, language)
            return
        }
        val items = files.joinToString(",") { "${it.id}:${it.revision}" }
        ensureBusinessSuccess(requestJson(
            path = "/api/file/trash-batch/", method = "POST", bearerToken = token,
            form = mapOf("items" to items, "language" to language.code),
        ))
    }

    internal suspend fun trashSummary(token: String, language: AppLanguage): TrashSummary {
        val response = requestJson(
            path = "/api/file/trash-summary/", method = "POST", bearerToken = token,
            form = mapOf("language" to language.code),
        )
        ensureBusinessSuccess(response)
        return TrashSummary(response.getString("snapshot"), response.getInt("count"))
    }

    internal suspend fun applyToTrash(token: String, language: AppLanguage, snapshot: String, purge: Boolean) {
        ensureBusinessSuccess(requestJson(
            path = if (purge) "/api/file/delete-all/" else "/api/file/restore-all/",
            method = "POST", bearerToken = token,
            form = mapOf("snapshot" to snapshot, "language" to language.code),
        ))
    }

    internal suspend fun purge(token: String, item: FileHit, language: AppLanguage) {
        fileAction("/api/file/delete/", token, item.id, item.revision, language)
    }

    internal suspend fun restore(token: String, item: FileHit, language: AppLanguage): RestoredFile {
        val json = fileAction("/api/file/restore/", token, item.id, item.revision, language)
        return RestoredFile(json.getLong("parentId"), json.getString("name"))
    }

    internal suspend fun searchFiles(
        token: String, language: AppLanguage, trash: Boolean, query: String, cursor: String,
    ): FilePage {
        val json = requestJson(
            path = "/api/file/search/", method = "POST", bearerToken = token,
            form = mapOf(
                "language" to language.code, "scope" to if (trash) "trash" else "disk",
                "q" to query, "cursor" to cursor,
            ),
        )
        ensureBusinessSuccess(json)
        val rows = json.getJSONArray("items")
        val items = List(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            FileHit(
                id = row.getLong("id"), name = row.getString("name"), revision = row.optString("revision"),
                directory = !trash && row.optBoolean("directory"),
                parentId = if (trash) null else row.getLong("parentId"),
                path = row.getString("path"), originalPath = row.optString("originalPath"),
                deletedAt = row.optString("deletedAt"), fuzzy = row.optBoolean("fuzzy"),
            )
        }
        return FilePage(items, json.getString("next"))
    }

    suspend fun getFilePreview(
        accessToken: String,
        fileId: Long,
        language: AppLanguage,
        revision: String = "",
    ): FilePreviewDescriptor {
        val json = requestJson(
            path = "/api/file/url/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "id" to fileId.toString(),
                "language" to language.code,
            ) + if (revision.isEmpty()) emptyMap() else mapOf("revision" to revision),
        )
        ensureBusinessSuccess(json)
        return FilePreviewDescriptor(
            url = json.optString("url"),
            type = json.optString("type"),
        )
    }

    suspend fun requestOssSts(
        accessToken: String,
        pathString: String,
        filename: String,
        parentId: Long,
        language: AppLanguage,
        usage: String,
        objectKey: String,
    ): OssStsToken {
        val json = requestJson(
            path = "/api/oss/sts/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "string_of_path" to pathString,
                "filename" to filename,
                "parent_id" to parentId.toString(),
                "language" to language.code,
                "usage" to usage,
                "upload_protocol" to "2",
                "object_key" to objectKey,
            ),
        )
        val message = json.optString("error_message")
        if (message != "success" && message != "same_file_name") {
            throw NotesServiceException.Business(message.ifBlank { "Unknown error" })
        }
        val key = json.optString("objectKey")
        if (!Regex("stage/[1-9][0-9]*/[0-9a-f]{32}").matches(key) ||
            (objectKey.isNotEmpty() && key != objectKey)
        ) throw NotesServiceException.Business("Invalid upload target")
        return OssStsToken(
            overwriteSameName = message == "same_file_name",
            region = json.optString("region"),
            bucket = json.optString("bucket"),
            accessKeyId = json.optString("accessKeyId"),
            accessKeySecret = json.optString("accessKeySecret"),
            securityToken = json.optString("securityToken"),
            objectKey = key,
            expiration = parseExpiration(json.optString("expiration")),
        )
    }

    suspend fun insertFileInfo(
        accessToken: String,
        pathString: String,
        filename: String,
        objectKey: String,
        parentId: Long,
        language: AppLanguage,
    ) {
        val json = requestJson(
            path = "/api/file/insert/",
            method = "POST",
            bearerToken = accessToken,
            form = mapOf(
                "string_of_path" to pathString,
                "filename" to filename,
                "object_key" to objectKey,
                "parent_id" to parentId.toString(),
                "language" to language.code,
            ),
        )
        // Only an explicit terminal response may release a completed upload.
        if (json.optString("error_code") == "rejected") {
            throw NotesServiceException.Business(json.optString("error_message"))
        }
        if (json.optString("error_message") != "success") throw NotesServiceException.Parse("")
    }

    suspend fun downloadText(url: String): String = withContext(Dispatchers.IO) {
        val connection = openRawConnection(url)
        try {
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (statusCode !in 200..299) {
                throw NotesServiceException.Http(statusCode, body)
            }
            body
        } finally {
            connection.disconnect()
        }
    }

    suspend fun downloadTextPreview(
        url: String,
        maxChars: Int,
    ): DownloadedTextPreview = withContext(Dispatchers.IO) {
        require(maxChars > 0)

        val connection = openRawConnection(url)

        try {
            val statusCode = connection.responseCode

            if (statusCode !in 200..299) {
                val body =
                    connection.errorStream
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        .orEmpty()

                throw NotesServiceException.Http(
                    statusCode,
                    body,
                )
            }

            val stream =
                connection.inputStream
                    ?: return@withContext DownloadedTextPreview(
                        text = "",
                        truncated = false,
                    )

            stream.bufferedReader().use { reader ->
                val result =
                    StringBuilder(
                        minOf(
                            maxChars,
                            64 * 1024,
                        )
                    )

                val buffer =
                    CharArray(
                        8 * 1024
                    )

                var remaining =
                    maxChars

                while (remaining > 0) {
                    val read =
                        reader.read(
                            buffer,
                            0,
                            minOf(
                                buffer.size,
                                remaining,
                            ),
                        )

                    if (read < 0) {
                        return@withContext DownloadedTextPreview(
                            text = result.toString(),
                            truncated = false,
                        )
                    }

                    result.append(
                        buffer,
                        0,
                        read,
                    )

                    remaining -=
                        read
                }

                /*
                 * Read one extra character only to determine whether the remote
                 * document contains more content. We deliberately do not keep it.
                 */
                DownloadedTextPreview(
                    text = result.toString(),
                    truncated =
                        reader.read() >= 0,
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun downloadToFile(
        url: String,
        destination: File,
        maxBytes: Long? = null,
    ) = withContext(
        Dispatchers.IO
    ) {
        require(
            maxBytes == null ||
                    maxBytes > 0L
        )

        val parentDir =
            destination.parentFile
                ?.apply {
                    mkdirs()
                }

        val tempFile =
            File.createTempFile(
                destination
                    .nameWithoutExtension
                    .takeIf {
                        it.length >= 3
                    }
                    ?: "tmp",
                ".download",
                parentDir,
            )

        var opened: HttpURLConnection? = null
        try {
            currentCoroutineContext().ensureActive()
            val connection = openRawConnection(url).also { opened = it }
            /*
             * Keep HTTP byte counts aligned with the object itself. The streaming
             * counter below remains authoritative even when Content-Length is not
             * supplied.
             */
            connection.setRequestProperty(
                "Accept-Encoding",
                "identity",
            )

            val statusCode =
                connection.responseCode

            if (
                statusCode !in
                200..299
            ) {
                val body =
                    connection
                        .errorStream
                        ?.bufferedReader()
                        ?.use {
                            it.readText()
                        }
                        .orEmpty()

                throw NotesServiceException.Http(
                    statusCode,
                    body,
                )
            }

            val contentLength =
                connection.getHeaderFieldLong(
                    "Content-Length",
                    -1L,
                )

            /*
             * Fast path: if the server supplies an object length, refuse the
             * preview before downloading the response body.
             */
            if (
                maxBytes != null &&
                contentLength >
                maxBytes
            ) {
                throw DownloadSizeLimitExceededException(
                    maxBytes
                )
            }

            BufferedInputStream(
                connection.inputStream
            ).use { input ->
                BufferedOutputStream(
                    tempFile.outputStream()
                ).use { output ->
                    val buffer =
                        ByteArray(
                            8 * 1024
                        )

                    var copiedBytes =
                        0L

                    val request = currentCoroutineContext()
                    while (true) {
                        request.ensureActive()
                        val read =
                            input.read(
                                buffer
                            )

                        if (
                            read < 0
                        ) {
                            break
                        }

                        val nextCopiedBytes =
                            copiedBytes +
                                    read.toLong()

                        /*
                         * Content-Length is optional and cannot be treated as the
                         * safety boundary. Enforce the same limit while streaming.
                         */
                        if (
                            maxBytes != null &&
                            nextCopiedBytes >
                            maxBytes
                        ) {
                            throw DownloadSizeLimitExceededException(
                                maxBytes
                            )
                        }

                        output.write(
                            buffer,
                            0,
                            read,
                        )

                        copiedBytes =
                            nextCopiedBytes
                    }

                    output.flush()
                }
            }

            currentCoroutineContext().ensureActive()
            moveDownloadedFile(
                tempFile,
                destination,
            )
        } finally {
            // Also covers cancellation, malformed URLs and failures during connection setup.
            try {
                opened?.disconnect()
            } finally {
                // A successful atomic move already removed this temporary path.
                tempFile.delete()
            }
        }
    }

    /**
     * Opens a ranged GET against the short-lived presigned [url].
     *
     * `Accept-Encoding: identity` is always sent so the byte offsets of a resumed download keep
     * matching the object, and [offset]/[ifMatchETag] turn the request into a conditional resume.
     * The caller owns the returned response and must [DownloadStreamResponse.close] it.
     */
    suspend fun openDownloadStream(
        url: String,
        offset: Long,
        ifMatchETag: String?,
    ): DownloadStreamResponse = withContext(Dispatchers.IO) {
        val connection = openRawConnection(url)
        var handedOver = false
        try {
            connection.setRequestProperty("Accept-Encoding", "identity")
            DownloadResumePolicy.rangeHeaderValue(offset)?.let { range ->
                connection.setRequestProperty("Range", range)
            }
            if (!ifMatchETag.isNullOrBlank()) {
                connection.setRequestProperty("If-Match", ifMatchETag)
            }
            val statusCode = connection.responseCode
            val etag = connection.getHeaderField("ETag").orEmpty().trim()
            val contentLength = connection.getHeaderFieldLong("Content-Length", -1L)
            when (statusCode) {
                in 200..299 -> {
                    handedOver = true
                    DownloadStreamResponse(
                        statusCode = statusCode,
                        etag = etag,
                        contentLength = contentLength,
                        inputStream = BufferedInputStream(connection.inputStream),
                        connection = connection,
                    )
                }

                // 412: remote object changed. 416: the requested range is not satisfiable.
                412, 416 -> DownloadStreamResponse(
                    statusCode = statusCode,
                    etag = etag,
                    contentLength = contentLength,
                    inputStream = ByteArrayInputStream(ByteArray(0)),
                    connection = connection,
                )

                else -> {
                    val body = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw NotesServiceException.Http(statusCode, body)
                }
            }
        } finally {
            if (!handedOver) {
                connection.disconnect()
            }
        }
    }

    private suspend fun requestJson(
        path: String,
        method: String,
        form: Map<String, String> = emptyMap(),
        bearerToken: String? = null,
    ): JSONObject = withContext(Dispatchers.IO) {
        ensureBaseUrl()
        val connection = createConnection(path, method, form, bearerToken)
        try {
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (statusCode !in 200..299) {
                throw NotesServiceException.Http(statusCode, body)
            }
            try {
                JSONObject(body)
            } catch (exception: JSONException) {
                throw NotesServiceException.Parse(body, exception)
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun createConnection(
        path: String,
        method: String,
        form: Map<String, String>,
        bearerToken: String?,
    ): HttpURLConnection {
        val encodedForm = encodeForm(form)
        val targetUrl = if (method.equals("GET", ignoreCase = true)) {
            val queryPrefix = if (encodedForm.isEmpty()) "" else "?$encodedForm"
            URL("$baseUrl$path$queryPrefix")
        } else {
            URL("$baseUrl$path")
        }
        require(targetUrl.protocol == "https" && targetUrl.userInfo == null)
        return (targetUrl.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = if (path == "/api/file/insert/" || path == "/api/file/restore-all/") 180_000 else 30_000
            setRequestProperty("Accept", "application/json")
            if (!bearerToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            if (!method.equals("GET", ignoreCase = true)) {
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                outputStream.use { output ->
                    output.write(encodedForm.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    private fun openRawConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
        }

    private fun moveDownloadedFile(source: File, destination: File) {
        destination.parentFile?.mkdirs()
        try {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    private fun encodeForm(form: Map<String, String>): String = form.entries.joinToString("&") { entry ->
        "${entry.key.urlEncode()}=${entry.value.urlEncode()}"
    }

    private fun String.urlEncode(): String = URLEncoder.encode(this, Charsets.UTF_8.name())

    private fun ensureBusinessSuccess(json: JSONObject) {
        val message = json.optString("error_message")
        if (message != "success") {
            throw NotesServiceException.Business(message.ifBlank { "Unknown error" })
        }
    }

    private fun ensureBaseUrl() {
        if (baseUrl.isBlank()) {
            throw NotesServiceException.MissingBaseUrl
        }
    }

    /**
     * Parses the ISO-8601 `expiration` of an STS ticket into Unix epoch seconds.
     *
     * A value that cannot be parsed yields 0, which callers treat as "expiration unknown".
     */
    private fun parseExpiration(raw: String?): Long {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return 0L
        val instant = runCatching { Instant.parse(value) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(value).toInstant(ZoneOffset.UTC) }.getOrNull()
        return instant?.epochSecond ?: 0L
    }

    private fun JSONObject.toDirectoryListing(): DirectoryListing = DirectoryListing(
        directories = optJSONArray("directories").toDirectoryEntries(),
        files = optJSONArray("files").toFileEntries(),
        paths = optJSONArray("paths")?.let { rows ->
            List(rows.length()) { level ->
                val row = rows.getJSONObject(level)
                PathSegment(level, row.getLong("id"), row.getString("name"))
            }
        }.orEmpty(),
    )

    private fun JSONArray?.toDirectoryEntries(): List<DirectoryEntry> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (index in 0 until length()) {
                val item = optJSONObject(index) ?: continue
                add(
                    DirectoryEntry(
                        id = item.optLongFlexible("id"),
                        name = item.optString("name"),
                    )
                )
            }
        }
    }

    private fun JSONArray?.toFileEntries(): List<FileEntry> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (index in 0 until length()) {
                val item = optJSONObject(index) ?: continue
                add(
                    FileEntry(
                        id = item.optLongFlexible("id"),
                        name = item.optString("name"),
                        type = item.optString("type"),
                        creationTime = item.optString("creation_time"),
                        lastModifiedTime = item.optString("last_modified_time"),
                        revision = item.optString("revision"),
                    )
                )
            }
        }
    }

    private fun JSONObject.optLongFlexible(
        key: String,
    ): Long {
        val raw = opt(key)
        if (
            raw == null ||
            raw === JSONObject.NULL
        ) {
            return 0L
        }
        if (raw is Number) {
            return raw.toLong()
        }
        if (raw is String) {
            return raw.toLongOrNull() ?: 0L
        }
        return 0L
    }
}
