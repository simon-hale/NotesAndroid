package com.notes.notes.core

import androidx.compose.runtime.Immutable

/**
 * Persistent upload phases.
 *
 * `TRANSFERRING` and `PAUSED` mean the OSS multipart upload still exists and the backend database
 * must not be touched. `METADATA_PENDING` means `CompleteMultipartUpload` already succeeded, so the
 * complete object exists in the bucket and only `/api/file/insert/` is still outstanding.
 */
enum class UploadPhase(val storageValue: String) {
    TRANSFERRING("transferring"),
    PAUSED("paused"),
    METADATA_PENDING("metadata_pending");

    companion object {
        fun fromStorage(raw: String?): UploadPhase =
            entries.firstOrNull { it.storageValue == raw } ?: TRANSFERRING
    }
}

/**
 * Persistent download phases.
 *
 * A paused download keeps its partial MediaStore item and byte count. `FAILED` is a terminal state of
 * one attempt: it keeps the same resumable state, but it is *not* a user pause, so it must survive a
 * process restart without ever being reported as "everything is paused". Only an explicit retry moves
 * such a transfer back to `TRANSFERRING`.
 *
 * `CANCELING` is the internal state of a destructive cancel that the user already asked for: the
 * transfer is neither running nor paused and cannot be resumed, and the worker unwinding behind it may
 * no longer turn its own ending into a business result. The record is deleted when the cancel completes,
 * and the next start finishes a cancel that process death interrupted.
 */
enum class DownloadPhase(val storageValue: String) {
    TRANSFERRING("transferring"),
    PAUSED("paused"),
    FAILED("failed"),
    CANCELING("canceling");

    /** True while the transfer may still be expected to transfer bytes on its own. */
    val isTransferring: Boolean get() = this == TRANSFERRING

    /** True while the user can start this transfer again. A cancel in flight cannot be resumed. */
    val isResumable: Boolean get() = this == PAUSED || this == FAILED

    /**
     * The phase a download keeps when its work item is gone.
     *
     * Only a record that still claims to be running is exposed as paused and therefore resumable; a user
     * pause, a terminal failure and a cancel in flight are facts that a missing work item cannot undo.
     */
    fun withoutLiveWork(): DownloadPhase = if (isTransferring) PAUSED else this

    companion object {
        /** Unknown values, including records written by older versions, mean "still transferring". */
        fun fromStorage(raw: String?): DownloadPhase =
            entries.firstOrNull { it.storageValue == raw } ?: TRANSFERRING
    }
}

/**
 * One-off notices a transfer worker wants to surface to the user once. They are persisted next to the
 * transfer because the worker has no way to talk to the UI directly.
 */
enum class TransferNotice(val storageValue: String) {
    NONE("none"),
    RESTARTED_REMOTE_CHANGED("restarted_remote_changed"),
    RESTARTED_PARTIAL_MISSING("restarted_partial_missing"),
    RESTARTED_RANGE_IGNORED("restarted_range_ignored"),
    SOURCE_CHANGED("source_changed");

    companion object {
        fun fromStorage(raw: String?): TransferNotice =
            entries.firstOrNull { it.storageValue == raw } ?: NONE
    }
}

/**
 * Persistent record of one logical upload.
 *
 * The transfer target (parentId, pathString, display name) is frozen here at creation time: credential
 * refreshes and metadata commits for an existing transfer must never be derived from whatever
 * directory the user happens to be browsing later.
 *
 * Credentials are deliberately absent: STS tickets, the JWT and presigned URLs are never persisted.
 */
@Immutable
data class UploadTransfer(
    val transferId: String,
    val accountKey: String,
    val sourceUri: String,
    val displayName: String,
    val expectedSize: Long,
    val lastModified: Long,
    val parentId: Long,
    val pathString: String,
    val language: String,
    val batchId: String,
    val batchTotalBytes: Long,
    val fileBytes: Long,
    val checkpointDir: String,
    val phase: UploadPhase,
    val bucket: String,
    val region: String,
    val objectKey: String,
    val uploadId: String,
    val notice: TransferNotice,
    val createdAt: Long,
    /** Last observed part progress, kept so a paused row can still show where it stopped. */
    val transferredBytes: Long,
) {
    val isMetadataPending: Boolean get() = phase == UploadPhase.METADATA_PENDING

    companion object {
        /**
         * The transfers a destructive cancel may remove: those whose multipart upload can still be
         * aborted.
         *
         * A `METADATA_PENDING` transfer is deliberately excluded. Its object is already complete in
         * OSS, so deleting the record would leave a complete object with no database row and no local
         * recovery state — an orphan the `AbortIncompleteMultipartUpload` lifecycle rule cannot clean
         * up, because nothing is incomplete any more. Such a transfer stays persisted until
         * `/api/file/insert/` succeeds.
         */
        fun destructivelyCancelable(transfers: List<UploadTransfer>): List<UploadTransfer> =
            transfers.filterNot { it.isMetadataPending }

        /** The transfers whose OSS object is complete and whose metadata insert is still outstanding. */
        fun metadataPending(transfers: List<UploadTransfer>): List<UploadTransfer> =
            transfers.filter { it.isMetadataPending }

        /**
         * Source documents that still have to stay readable.
         *
         * Only uploads that have not completed their OSS transfer need their picked document: a
         * metadata-pending upload already uploaded everything and only keeps a small recovery record.
         */
        fun sourceDocumentsInUse(transfers: List<UploadTransfer>): Set<String> =
            transfers.asSequence()
                .filterNot { it.isMetadataPending }
                .map { it.sourceUri }
                .filter { it.isNotEmpty() }
                .toSet()
    }
}

/**
 * Persistent record of one logical download.
 *
 * The presigned URL is intentionally missing: every resume attempt asks `/api/file/url/` again.
 */
@Immutable
data class DownloadTransfer(
    val transferId: String,
    val accountKey: String,
    val fileId: Long,
    val fileName: String,
    val destinationUri: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val etag: String,
    val language: String,
    val phase: DownloadPhase,
    val notice: TransferNotice,
    val createdAt: Long,
    val revision: String = "",
) {
    // Existing tasks created before revision pinning have no revision.
    fun conflictsWithRevision(selected: String) =
        selected.isNotEmpty() && revision.isNotEmpty() && selected != revision

    /**
     * The state one running attempt publishes.
     *
     * The phase is deliberately absent: an attempt only ever reports bytes, its destination and notices,
     * so it can neither resurrect a pause the user asked for nor overwrite a terminal failure that was
     * recorded next to it.
     */
    fun withAttemptProgress(
        fileName: String,
        destinationUri: String,
        downloadedBytes: Long,
        totalBytes: Long,
        etag: String,
        notice: TransferNotice,
    ): DownloadTransfer = copy(
        fileName = fileName,
        destinationUri = destinationUri,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        etag = etag,
        notice = notice,
    )

    /**
     * The persistent result of a failed attempt — but only for the attempt that is still running.
     *
     * The stored phase owns the decision. Once the user paused this transfer, or a destructive cancel
     * owns it, or it already failed, an error that an old worker reports afterwards belongs to nobody and
     * the record must keep the state the user created. Everything a later resume needs — bytes, length,
     * ETag, destination, name and notice — is kept exactly as it is either way.
     */
    fun failedAttemptIfRunning(): DownloadTransfer =
        if (phase.isTransferring) copy(phase = DownloadPhase.FAILED) else this

    /**
     * The state a download enters the moment the user cancels it.
     *
     * Announced before the worker is asked to stop, so that the worker's own ending can no longer be
     * mistaken for a business result while the cancel is unwinding.
     */
    fun asCancelling(): DownloadTransfer =
        if (phase == DownloadPhase.CANCELING) this else copy(phase = DownloadPhase.CANCELING)
}

/** Upload row shown by the disk screen, merged from the transfer store and live WorkManager state. */
@Immutable
data class UploadTransferEntry(
    val transferId: String,
    val displayName: String,
    val phase: UploadPhase,
    val fileBytes: Long,
    val transferredBytes: Long,
    val waitingForNetwork: Boolean,
)

/** Download row shown by the downloaded-files sheet. */
@Immutable
data class DownloadTransferEntry(
    val transferId: String,
    val fileName: String,
    val phase: DownloadPhase,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val waitingForNetwork: Boolean,
) {
    val fraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/** What the ring inside the download-drawer button currently communicates. */
enum class DownloadRingMode {
    /** No active and no paused download: the button keeps its plain idle look. */
    HIDDEN,

    /** Green ring filled by the current round's byte progress. */
    DETERMINATE,

    /** Green ring that spins because at least one member's size is not known yet. */
    INDETERMINATE,

    /**
     * Yellow full ring: no download is running, but at least one task is paused and can be resumed.
     * It never means "download finished".
     */
    PAUSED,
}

/**
 * Ring state of one download round.
 *
 * The value is produced by the download round accounting together with the transfer rows, so the ring
 * and the list always describe the same instant.
 */
@Immutable
data class DownloadRingState(
    val mode: DownloadRingMode = DownloadRingMode.HIDDEN,
    /** Byte progress of the current round, meaningful for [DownloadRingMode.DETERMINATE] only. */
    val progress: Float = 0f,
) {
    val visible: Boolean get() = mode != DownloadRingMode.HIDDEN

    companion object {
        val Hidden = DownloadRingState()

        val Paused = DownloadRingState(mode = DownloadRingMode.PAUSED, progress = 1f)

        val Indeterminate = DownloadRingState(mode = DownloadRingMode.INDETERMINATE)

        fun determinate(progress: Float): DownloadRingState = DownloadRingState(
            mode = DownloadRingMode.DETERMINATE,
            progress = progress.coerceIn(0f, 1f),
        )
    }
}
