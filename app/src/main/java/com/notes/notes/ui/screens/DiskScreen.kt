@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.notes.notes.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notes.notes.core.AppLanguage
import com.notes.notes.core.AppStrings
import com.notes.notes.core.AppTab
import com.notes.notes.core.DirectoryEntry
import com.notes.notes.core.DownloadDrawerIndicator
import com.notes.notes.core.DownloadPhase
import com.notes.notes.core.DownloadRingMode
import com.notes.notes.core.DownloadRingState
import com.notes.notes.core.DownloadedFileEntry
import com.notes.notes.core.FileEntry
import com.notes.notes.core.NotesUiState
import com.notes.notes.core.SortDirection
import com.notes.notes.core.SortKey
import com.notes.notes.core.ThemeMode
import com.notes.notes.core.UploadCandidate
import com.notes.notes.core.UploadPhase
import com.notes.notes.core.UploadTransferEntry
import com.notes.notes.core.label
import com.notes.notes.core.stringsFor
import com.notes.notes.ui.NotesAppViewModel
import com.notes.notes.ui.components.ActionChip
import com.notes.notes.ui.components.BreadcrumbBar
import com.notes.notes.ui.components.ChipProgressRing
import com.notes.notes.ui.components.DirectoryPlaceholder
import com.notes.notes.ui.components.FloatingToolbar
import com.notes.notes.ui.components.GlassPanel
import com.notes.notes.ui.components.IconBubble
import com.notes.notes.ui.components.InfoPill
import com.notes.notes.ui.components.LoadingCard
import com.notes.notes.ui.components.LoginReminderCard
import com.notes.notes.ui.components.NotesAlertDialog
import com.notes.notes.ui.components.NotesModalBottomSheet
import com.notes.notes.ui.components.NotesGroupRadius
import com.notes.notes.ui.components.NotesGroupShape
import com.notes.notes.ui.components.NotesPage
import com.notes.notes.ui.components.RowActionButton
import com.notes.notes.ui.components.ScreenHeader
import com.notes.notes.ui.components.SectionDivider
import com.notes.notes.ui.components.SectionListCard
import com.notes.notes.ui.components.SectionRow
import com.notes.notes.ui.components.SelectionCheck
import com.notes.notes.ui.components.StatusCard
import com.notes.notes.ui.components.notesFeedback
import com.notes.notes.ui.components.notesLabel
import com.notes.notes.ui.theme.LocalNotesExtraColors
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun DiskScreen(
    uiState: NotesUiState,
    viewModel: NotesAppViewModel,
    contentBottomPadding: Dp,
) {
    val strings = stringsFor(uiState.settings.language)
    val context = androidx.compose.ui.platform.LocalContext.current
    val listState = rememberLazyListState()
    var sortSheetVisible by rememberSaveable { mutableStateOf(false) }
    var uploadSheetVisible by rememberSaveable { mutableStateOf(false) }
    var downloadTransfersSheetVisible by rememberSaveable { mutableStateOf(false) }
    var downloadedFilesSheetVisible by rememberSaveable { mutableStateOf(false) }
    var createFolderDraft by rememberSaveable { mutableStateOf("") }
    var renameDirectoryTarget by remember { mutableStateOf<DirectoryEntry?>(null) }
    var renameFileTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteDirectoryTarget by remember { mutableStateOf<DirectoryEntry?>(null) }
    var deleteFileTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteDownloadedFileTarget by remember { mutableStateOf<DownloadedFileEntry?>(null) }
    var renameDraft by rememberSaveable { mutableStateOf("") }
    var cancelTransferTarget by remember { mutableStateOf<CancelTransferTarget?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val candidates = uris.mapNotNull { uri -> resolveUploadCandidate(context, uri) }
        viewModel.chooseUploadCandidates(candidates)
    }

    LaunchedEffect(uiState.disk.downloadTransfers.isEmpty()) {
        if (uiState.disk.downloadTransfers.isEmpty()) {
            downloadTransfersSheetVisible = false
        }
    }

    val viewportPaddingKey = remember(
        uiState.session.isLoggedIn,
        uiState.disk.isLoading,
        uiState.disk.errorMessage,
        uiState.disk.statusMessage,
        uiState.disk.paths.size,
        uiState.disk.directories.size,
        uiState.disk.files.size,
    ) {
        DiskViewportPaddingKey(
            isLoggedIn = uiState.session.isLoggedIn,
            isLoading = uiState.disk.isLoading,
            errorMessage = uiState.disk.errorMessage,
            statusMessage = uiState.disk.statusMessage,
            pathCount = uiState.disk.paths.size,
            directoryCount = uiState.disk.directories.size,
            fileCount = uiState.disk.files.size,
        )
    }

    NotesPage(
        active = uiState.currentTab == AppTab.DISK,
        header = {
            val titleBar = @Composable {
                ScreenHeader(title = strings.nav.disk) {
                    if (uiState.disk.downloadTransfers.isNotEmpty()) {
                        DownloadTransfersActionChip(
                            ring = uiState.disk.downloadRing,
                            indicator = uiState.disk.downloadDrawerIndicator,
                            language = uiState.settings.language,
                            strings = strings,
                            onClick = {
                                viewModel.clearDownloadDrawerIndicator()
                                downloadTransfersSheetVisible = true
                            },
                        )
                    }
                    ActionChip(
                        icon = Icons.Outlined.Inventory2,
                        contentDescription = notesLabel("已下载文件", "Downloaded files"),
                        onClick = {
                            downloadedFilesSheetVisible = true
                            viewModel.loadDownloadedFiles()
                        },
                    )
                    ActionChip(
                        icon = diskThemeModeIcon(uiState.settings.theme.mode),
                        contentDescription = strings.theme.mode,
                        stateDescription = uiState.settings.theme.mode.label(strings),
                        onClick = viewModel::toggleThemeMode,
                    )
                }
            }
            val controls = @Composable {
                FloatingToolbar(Modifier.fillMaxWidth(), outline = NotesGroupShape) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BreadcrumbBar(
                            paths = uiState.disk.paths,
                            rootLabel = strings.fileDisk.root,
                            onOpenRoot = viewModel::openRootDirectory,
                            onPathClick = viewModel::jumpToPath,
                        )
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ActionChip(Icons.Outlined.UploadFile, { uploadSheetVisible = true }, strings.fileDisk.openUploadDialog)
                                ActionChip(Icons.Outlined.SwapVert, { sortSheetVisible = true }, strings.fileDisk.sortOptionsTitle)
                                ActionChip(Icons.Outlined.Refresh, viewModel::refreshCurrentDirectory, strings.fileDisk.refreshDirectory)
                            }
                        }
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 600.dp || (maxHeight < 440.dp && maxWidth >= 520.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(.44f)) { titleBar() }
                        Box(Modifier.weight(.56f)) { controls() }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        titleBar()
                        controls()
                    }
                }
            }
        },
    ) { topInset ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val viewportExtension = rememberLazyViewportExtensionPadding(
                listState = listState,
                viewportHeight = (maxHeight - topInset).coerceAtLeast(0.dp),
                contentKey = viewportPaddingKey,
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = topInset,
                    bottom = contentBottomPadding + viewportExtension,
                ),
                verticalArrangement = Arrangement.Top,
            ) {
                if (!uiState.session.isLoggedIn) {

                    item(
                        key = "disk-login-reminder",
                    ) {
                        LoginReminderCard(
                            message =
                                strings.auth.loginFirst,
                            actionLabel =
                                strings.common.login,
                            onAction = {
                                viewModel.setCurrentTab(
                                    AppTab.ACCOUNT
                                )
                            },
                        )
                    }
                } else {
                    when {
                        uiState.disk.errorMessage
                            .isNotBlank() -> {

                            item(
                                key = "disk-error",
                            ) {
                                StatusCard(
                                    title =
                                        strings.fileDisk
                                            .directoryLoadFailed,
                                    body =
                                        uiState.disk.errorMessage,
                                    actionLabel =
                                        strings.common.retry,
                                    onAction =
                                        viewModel::
                                        refreshCurrentDirectory,
                                )
                            }
                        }

                        uiState.disk.isLoading -> {

                            item(
                                key = "disk-loading",
                            ) {
                                DirectoryPlaceholder(
                                    strings.fileDisk
                                        .directoryLoading
                                )
                            }
                        }

                        uiState.disk.statusMessage
                            .isNotBlank() &&
                                uiState.disk.directories
                                    .isEmpty() &&
                                uiState.disk.files
                                    .isEmpty() -> {

                            item(
                                key = "disk-empty",
                            ) {
                                StatusCard(
                                    title =
                                        strings.fileDisk
                                            .directoryEmpty,
                                    body =
                                        strings.reading
                                            .refreshHint,
                                )
                            }
                        }
                    }

                    val hasEntries =
                        !uiState.disk.isLoading &&
                                (
                                        uiState.disk.directories
                                            .isNotEmpty() ||
                                                uiState.disk.files
                                                    .isNotEmpty()
                                        )

                    if (hasEntries) {

                        val directoryCount =
                            uiState.disk.directories.size

                        val totalEntryCount =
                            directoryCount +
                                    uiState.disk.files.size

                        itemsIndexed(
                            items =
                                uiState.disk.directories,
                            key = {
                                    _,
                                    directory,
                                ->
                                "directory-${directory.id}"
                            },
                            contentType = {
                                    _,
                                    _,
                                ->
                                "disk-directory"
                            },
                        ) {
                                index,
                                directory,
                            ->

                            DiskLazyEntryContainer(
                                globalIndex = index,
                                totalCount =
                                    totalEntryCount,
                            ) {
                                DirectoryCard(
                                    directory =
                                        directory,
                                    onOpen = {
                                        viewModel
                                            .openDirectory(
                                                directory
                                            )
                                    },
                                    onRename = {
                                        renameDirectoryTarget =
                                            directory

                                        renameDraft =
                                            directory.name
                                    },
                                    onDelete = {
                                        deleteDirectoryTarget =
                                            directory
                                    },
                                )
                            }
                        }

                        /*
                         * Files continue directly after directories in the same
                         * visual card, but are independently lazy.
                         */
                        itemsIndexed(
                            items =
                                uiState.disk.files,
                            key = {
                                    _,
                                    file,
                                ->
                                "file-${file.id}"
                            },
                            contentType = {
                                    _,
                                    _,
                                ->
                                "disk-file"
                            },
                        ) {
                                index,
                                file,
                            ->

                            val globalIndex =
                                directoryCount +
                                        index

                            DiskLazyEntryContainer(
                                globalIndex =
                                    globalIndex,
                                totalCount =
                                    totalEntryCount,
                            ) {
                                FileCard(
                                    file =
                                        file,
                                    selected =
                                        uiState.reading
                                            .selectedFile
                                            ?.id ==
                                                file.id,
                                    onSelect = {
                                        viewModel
                                            .selectReadingFile(
                                                file
                                            )
                                    },
                                    onRename = {
                                        renameFileTarget =
                                            file

                                        renameDraft =
                                            file.name
                                    },
                                    onDelete = {
                                        deleteFileTarget =
                                            file
                                    },
                                    onDownload = {
                                        viewModel
                                            .downloadFile(
                                                file
                                            )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (sortSheetVisible) {
        SortBottomSheet(
            uiState = uiState,
            onDismiss = { sortSheetVisible = false },
            onApply = { key, direction ->
                viewModel.applySort(key, direction)
                sortSheetVisible = false
            },
        )
    }

    if (downloadTransfersSheetVisible) {
        DownloadTransfersBottomSheet(
            uiState = uiState,
            onDismiss = {
                viewModel.clearDownloadDrawerIndicator()
                downloadTransfersSheetVisible = false
            },
            onPauseDownload = viewModel::pauseDownload,
            onResumeDownload = viewModel::resumeDownload,
            onDeleteDownload = viewModel::cancelDownload,
            onPauseAll = viewModel::pauseAllDownloads,
            onResumeAll = viewModel::resumeAllDownloads,
            onDeleteAll = {
                cancelTransferTarget =
                    CancelTransferTarget.DownloadAll
            },
        )
    }

    if (downloadedFilesSheetVisible) {
        DownloadedFilesBottomSheet(
            uiState = uiState,
            onDismiss = {
                downloadedFilesSheetVisible = false
            },
            onRetry = viewModel::loadDownloadedFiles,
            onOpenFile = { file ->
                openDownloadedFile(
                    context,
                    file,
                    strings.common.unknownError,
                )
            },
            onDeleteFile = { file ->
                deleteDownloadedFileTarget = file
            },
        )
    }

    if (uploadSheetVisible) {
        UploadBottomSheet(
            folderName = createFolderDraft,
            onFolderNameChange = { createFolderDraft = it },
            uploadCandidates = uiState.disk.uploadCandidates,
            uploadTransfers = uiState.disk.uploadTransfers,
            isUploading = uiState.disk.isUploading,
            transferActionBusy = uiState.disk.transferActionBusy,
            onDismiss = {
                uploadSheetVisible = false
            },
            onCreateFolder = {
                viewModel.createDirectory(createFolderDraft)
                createFolderDraft = ""
            },
            onPickFiles = {
                filePicker.launch(arrayOf("*/*"))
            },
            onRemoveCandidate = viewModel::removeUploadCandidate,
            onClearCandidates = viewModel::clearUploadCandidates,
            onUpload = viewModel::uploadSelectedFiles,
            onPauseUpload = viewModel::pauseUpload,
            onResumeUpload = viewModel::resumeUpload,
            onDeleteUploadTransfer = { transferId ->
                cancelTransferTarget =
                    CancelTransferTarget.Upload(transferId)
            },
            onPauseAllUploads = viewModel::pauseAllUploads,
            onResumeAllUploads = viewModel::resumeAllUploads,
            onDeleteAllUploads = {
                cancelTransferTarget =
                    CancelTransferTarget.UploadAll
            },
            language = uiState.settings.language,
            strings = strings,
        )
    }

    when (val target = cancelTransferTarget) {
        null -> Unit

        is CancelTransferTarget.Upload -> {
            ConfirmCancelTransferDialog(
                onDismiss = {
                    cancelTransferTarget = null
                },
                onConfirm = {
                    viewModel.cancelUpload(
                        target.transferId
                    )
                    cancelTransferTarget = null
                },
                strings = strings,
            )
        }

        CancelTransferTarget.UploadAll -> {
            ConfirmDeleteAllTransfersDialog(
                language = uiState.settings.language,
                isUpload = true,
                onDismiss = {
                    cancelTransferTarget = null
                },
                onConfirm = {
                    viewModel.deleteAllUploads()
                    cancelTransferTarget = null
                },
            )
        }

        CancelTransferTarget.DownloadAll -> {
            ConfirmDeleteAllTransfersDialog(
                language = uiState.settings.language,
                isUpload = false,
                onDismiss = {
                    cancelTransferTarget = null
                },
                onConfirm = {
                    viewModel.deleteAllDownloads()
                    cancelTransferTarget = null
                },
            )
        }
    }

    renameDirectoryTarget?.let { directory ->
        RenameDialog(
            title = strings.fileDisk.changeDirectoryTitle,
            label = strings.fileDisk.renameNewName,
            hint = strings.fileDisk.renameDirectoryHint,
            value = renameDraft,
            onValueChange = { renameDraft = it },
            onDismiss = { renameDirectoryTarget = null },
            onConfirm = {
                viewModel.renameDirectory(directory, renameDraft)
                renameDirectoryTarget = null
            },
            strings = strings,
        )
    }

    renameFileTarget?.let { file ->
        RenameDialog(
            title = strings.fileDisk.changeFileTitle,
            label = strings.fileDisk.renameNewName,
            hint = strings.fileDisk.renameFileHint,
            value = renameDraft,
            onValueChange = { renameDraft = it },
            onDismiss = { renameFileTarget = null },
            onConfirm = {
                viewModel.renameFile(file, renameDraft)
                renameFileTarget = null
            },
            strings = strings,
        )
    }

    deleteDirectoryTarget?.let { directory ->
        DeleteDialog(
            title = strings.fileDisk.deleteDirectory,
            description = strings.fileDisk.deleteDirectoryPrompt,
            targetName = directory.name,
            onDismiss = { deleteDirectoryTarget = null },
            onConfirm = {
                viewModel.deleteDirectory(directory)
                deleteDirectoryTarget = null
            },
            strings = strings,
        )
    }

    deleteFileTarget?.let { file ->
        DeleteDialog(
            title = strings.fileDisk.deleteFile,
            description = strings.fileDisk.deleteFilePrompt,
            targetName = file.name,
            onDismiss = { deleteFileTarget = null },
            onConfirm = {
                viewModel.deleteFile(file)
                deleteFileTarget = null
            },
            strings = strings,
        )
    }

    deleteDownloadedFileTarget?.let { file ->
        DeleteDialog(
            title = strings.fileDisk.deleteFile,
            description = strings.fileDisk.deleteDownloadedFilePrompt,
            targetName = file.name,
            onDismiss = { deleteDownloadedFileTarget = null },
            onConfirm = {
                viewModel.deleteDownloadedFile(file)
                deleteDownloadedFileTarget = null
            },
            strings = strings,
        )
    }
}

/**
 * Entry point to the running downloads.
 *
 * The ring inside the button mirrors the byte progress of the current download round. It is drawn
 * against the inner edge of the icon. The progress and notification state are also exposed to
 * accessibility services as the button's state description.
 */
@Composable
private fun DownloadTransfersActionChip(
    ring: DownloadRingState,
    indicator: DownloadDrawerIndicator,
    language: AppLanguage,
    strings: AppStrings,
    onClick: () -> Unit,
) {
    val extraColors =
        LocalNotesExtraColors.current

    val ringDescription =
        downloadRingDescription(
            ring = ring,
            language = language,
            strings = strings,
        )

    val indicatorDescription =
        when (indicator) {
            DownloadDrawerIndicator.NONE ->
                null

            DownloadDrawerIndicator.NEW_DOWNLOAD ->
                strings.transfers
                    .downloadDrawerNewIndicator

            DownloadDrawerIndicator.FAILED ->
                strings.transfers
                    .downloadDrawerFailedIndicator
        }

    val stateDescription =
        if (
            indicatorDescription == null
        ) {
            ringDescription
        } else {
            "$ringDescription; $indicatorDescription"
        }

    // The 42dp visual sits inside a 48dp hit area. Anchor the dot to the visual edge.
    Box(modifier = Modifier.size(48.dp)) {
        ActionChip(
            icon =
                Icons.Outlined.Download,
            onClick =
                onClick,
            contentDescription =
                strings.transfers.downloadRingButton,
            stateDescription =
                stateDescription,
            progressRing =
                if (ring.visible) {
                    ChipProgressRing(
                        progress =
                            if (
                                ring.mode ==
                                DownloadRingMode.INDETERMINATE
                            ) {
                                null
                            } else {
                                ring.progress
                            },
                        color =
                            when (ring.mode) {
                                DownloadRingMode.PAUSED ->
                                    extraColors.warning

                                else ->
                                    extraColors.success
                            },
                    )
                } else {
                    null
                },
        )

        val indicatorColor =
            when (indicator) {
                DownloadDrawerIndicator.NONE ->
                    null

                DownloadDrawerIndicator.NEW_DOWNLOAD ->
                    extraColors.success

                DownloadDrawerIndicator.FAILED ->
                    extraColors.danger
            }

        if (indicatorColor != null) {
            Surface(
                modifier =
                    Modifier
                        .size(8.dp)
                        .align(
                            Alignment.TopEnd
                        )
                        .offset(
                            x = (-5).dp,
                            y = 5.dp,
                        ),
                shape =
                    CircleShape,
                color =
                    indicatorColor,
                shadowElevation =
                    0.dp,
            ) {}
        }
    }
}

/** What the ring means, in words, for accessibility services. */
private fun downloadRingDescription(
    ring: DownloadRingState,
    language: AppLanguage,
    strings: AppStrings,
): String = when (ring.mode) {
    DownloadRingMode.DETERMINATE -> strings.format(
        strings.transfers.downloadRingProgressTemplate,
        language.asLocale(),
        (ring.progress.coerceIn(0f, 1f) * 100f).roundToInt(),
    )

    DownloadRingMode.INDETERMINATE -> strings.transfers.downloadRingIndeterminate

    // A full yellow ring means "paused", never "finished".
    DownloadRingMode.PAUSED -> strings.transfers.downloadRingPaused

    DownloadRingMode.HIDDEN -> strings.transfers.downloadRingIdle
}

/*
 * One lazy row of the directory/file group.
 *
 * Every row is independently lazy while adjacent rows visually join into
 * the same rounded SectionListCard used by the previous eager implementation.
 */
@Composable
private fun DiskLazyEntryContainer(
    globalIndex: Int,
    totalCount: Int,
    content: @Composable () -> Unit,
) {
    if (totalCount <= 0) {
        return
    }

    val isFirst =
        globalIndex == 0

    val isLast =
        globalIndex ==
                totalCount - 1

    val shape = remember(isFirst, isLast) {
        val top = if (isFirst) NotesGroupRadius else 0.dp
        val bottom = if (isLast) NotesGroupRadius else 0.dp
        RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
    }

    val extraColors =
        LocalNotesExtraColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .diskGroupedEntrySurface(
                shape = shape,
                backgroundColor =
                    extraColors.panelTop,
                borderColor =
                    extraColors.borderStrong,
                keepTopBorder =
                    isFirst,
                keepBottomBorder =
                    isLast,
            ),
    ) {
        content()

        if (!isLast) {
            SectionDivider()
        }
    }
}

private fun Modifier.diskGroupedEntrySurface(
    shape: Shape,
    backgroundColor: Color,
    borderColor: Color,
    keepTopBorder: Boolean,
    keepBottomBorder: Boolean,
): Modifier =
    this
        .clip(shape)
        .background(
            color = backgroundColor,
            shape = shape,
        )
        .drawWithCache {
            val strokeWidth =
                1.dp.toPx()

            val coverHeight =
                strokeWidth * 2f

            val coverWidth =
                (
                        size.width -
                                strokeWidth * 2f
                        ).coerceAtLeast(0f)

            val outline =
                shape.createOutline(
                    size = size,
                    layoutDirection =
                        layoutDirection,
                    density = this,
                )

            val stroke =
                Stroke(
                    width = strokeWidth
                )

            onDrawBehind {
                drawOutline(
                    outline = outline,
                    color = borderColor,
                    style = stroke,
                )

                /*
                 * Erase only the INNER horizontal border.
                 *
                 * Keep one stroke-width on each side so adjacent lazy rows
                 * still form one continuous outer card border.
                 */
                if (!keepTopBorder) {
                    drawRect(
                        color =
                            backgroundColor,
                        topLeft =
                            Offset(
                                x = strokeWidth,
                                y = 0f,
                            ),
                        size =
                            Size(
                                width =
                                    coverWidth,
                                height =
                                    coverHeight,
                            ),
                    )
                }

                if (!keepBottomBorder) {
                    drawRect(
                        color =
                            backgroundColor,
                        topLeft =
                            Offset(
                                x = strokeWidth,
                                y =
                                    (
                                            size.height -
                                                    coverHeight
                                            )
                                        .coerceAtLeast(
                                            0f
                                        ),
                            ),
                        size =
                            Size(
                                width =
                                    coverWidth,
                                height =
                                    coverHeight,
                            ),
                    )
                }
            }
        }

@Composable
private fun DirectoryCard(
    directory: DirectoryEntry,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    SectionRow(
        title = directory.name,
        icon = Icons.Outlined.Folder,
        emphasizeIconBackground = true,
        scrollableTitle = true,
        onClick = onOpen,
        trailing = {
            RowActionButton(icon = Icons.Outlined.Edit, contentDescription = notesLabel("重命名", "Rename"), onClick = onRename)
            RowActionButton(
                contentDescription = notesLabel("删除", "Delete"),
                icon = Icons.Outlined.Delete,
                onClick = onDelete,
                tint = MaterialTheme.colorScheme.error,
                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            )
        },
    )
}

@Composable
private fun FileCard(
    file: FileEntry,
    selected: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDownload: () -> Unit,
) {
    val (icon, iconTint) = fileVisual(file)
    SectionRow(
        title = file.name,
        subtitle = fileMetadata(file),
        icon = if (selected) Icons.Rounded.Check else icon,
        iconTint = iconTint,
        selected = selected,
        scrollableTitle = true,
        onClick = onSelect,
        trailing = {
            RowActionButton(icon = Icons.Outlined.Download, contentDescription = notesLabel("下载", "Download"), onClick = onDownload)
            RowActionButton(icon = Icons.Outlined.Edit, contentDescription = notesLabel("重命名", "Rename"), onClick = onRename)
            RowActionButton(
                contentDescription = notesLabel("删除", "Delete"),
                icon = Icons.Outlined.Delete,
                onClick = onDelete,
                tint = MaterialTheme.colorScheme.error,
                containerColor = LocalNotesExtraColors.current.danger.copy(alpha = 0.12f),
            )
        },
    )
}

private enum class SheetActionStyle { Accent, Quiet, Primary, Destructive }

/** Compact visible capsule inside Material's full touch target. Let a FlowRow wrap at large font sizes. */
@Composable
private fun SheetAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    style: SheetActionStyle = SheetActionStyle.Accent,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val ink = when (style) {
        SheetActionStyle.Accent -> colors.primary
        SheetActionStyle.Quiet -> colors.onSurfaceVariant
        SheetActionStyle.Primary -> colors.onPrimary
        SheetActionStyle.Destructive -> colors.error
    }
    val fill = when {
        !enabled -> colors.onSurface.copy(alpha = .055f)
        style == SheetActionStyle.Primary -> colors.primary
        style == SheetActionStyle.Quiet -> colors.surfaceVariant
        else -> ink.copy(alpha = .085f)
    }
    val outline = when {
        !enabled -> colors.onSurface.copy(alpha = .075f)
        style == SheetActionStyle.Primary -> colors.primary
        else -> ink.copy(alpha = .20f)
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = fill,
        contentColor = if (enabled) ink else colors.onSurface.copy(alpha = .38f),
        border = BorderStroke(1.dp, outline),
        interactionSource = source,
        modifier = modifier.notesFeedback(source, CircleShape, enabled),
    ) {
        Row(
            Modifier.heightIn(min = 34.dp).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun TransferActions(
    label: String,
    pause: Boolean,
    showToggle: Boolean,
    showDelete: Boolean,
    busy: Boolean,
    language: AppLanguage,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    if (!showToggle && !showDelete) return
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        if (showToggle) {
            SheetAction(
                label = label, enabled = !busy,
                icon = if (pause) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                onClick = { if (pause) onPauseAll() else onResumeAll() },
            )
        }
        if (showDelete) {
            SheetAction(
                label = when (language) {
                    AppLanguage.ZH_CN -> "全部删除"
                    AppLanguage.EN_US -> "Delete all"
                },
                enabled = !busy, style = SheetActionStyle.Destructive,
                icon = Icons.Outlined.Delete, onClick = onDeleteAll,
            )
        }
    }
}

@Composable
private fun SortBottomSheet(
    uiState: NotesUiState,
    onDismiss: () -> Unit,
    onApply: (SortKey, SortDirection) -> Unit,
) {
    val strings = stringsFor(uiState.settings.language)
    NotesModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(strings.fileDisk.sortOptionsTitle, style = MaterialTheme.typography.titleLarge)
            SectionListCard {
                SortOption(strings.fileDisk.sortNameAscending, uiState.disk.sortKey == SortKey.NAME && uiState.disk.directorySortDirection == SortDirection.ASC) {
                    onApply(SortKey.NAME, SortDirection.ASC)
                }
                SectionDivider()
                SortOption(strings.fileDisk.sortNameDescending, uiState.disk.sortKey == SortKey.NAME && uiState.disk.directorySortDirection == SortDirection.DESC) {
                    onApply(SortKey.NAME, SortDirection.DESC)
                }
                SectionDivider()
                SortOption(strings.fileDisk.sortCreationNewest, uiState.disk.sortKey == SortKey.CREATED && uiState.disk.sortDirection == SortDirection.DESC) {
                    onApply(SortKey.CREATED, SortDirection.DESC)
                }
                SectionDivider()
                SortOption(strings.fileDisk.sortCreationOldest, uiState.disk.sortKey == SortKey.CREATED && uiState.disk.sortDirection == SortDirection.ASC) {
                    onApply(SortKey.CREATED, SortDirection.ASC)
                }
                SectionDivider()
                SortOption(strings.fileDisk.sortModifiedNewest, uiState.disk.sortKey == SortKey.UPDATED && uiState.disk.sortDirection == SortDirection.DESC) {
                    onApply(SortKey.UPDATED, SortDirection.DESC)
                }
                SectionDivider()
                SortOption(strings.fileDisk.sortModifiedOldest, uiState.disk.sortKey == SortKey.UPDATED && uiState.disk.sortDirection == SortDirection.ASC) {
                    onApply(SortKey.UPDATED, SortDirection.ASC)
                }
            }
        }
    }
}

@Composable
private fun SortOption(label: String, selected: Boolean, onClick: () -> Unit) {
    SectionRow(
        title = label,
        selected = selected,
        onClick = onClick,
        trailing = { SelectionCheck(selected) },
    )
}

@Composable
private fun DownloadedFilesBottomSheet(
    uiState: NotesUiState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onOpenFile: (DownloadedFileEntry) -> Unit,
    onDeleteFile: (DownloadedFileEntry) -> Unit,
) {
    val strings = stringsFor(uiState.settings.language)

    NotesModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Download/Notes",
                style = MaterialTheme.typography.titleLarge,
            )

            when {
                uiState.disk.isLoadingDownloadedFiles -> {
                    LoadingCard(strings.fileDisk.directoryLoading)
                }

                uiState.disk.downloadedFilesError.isNotBlank() -> {
                    StatusCard(
                        title = "Download/Notes",
                        body = uiState.disk.downloadedFilesError,
                        actionLabel = strings.common.retry,
                        onAction = onRetry,
                    )
                }

                uiState.disk.downloadedFiles.isEmpty() -> {
                    Text(
                        text = strings.fileDisk.directoryEmpty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalNotesExtraColors.current.textMuted,
                    )
                }

                else -> {
                    SectionListCard {
                        uiState.disk.downloadedFiles.forEachIndexed { index, file ->
                            val (icon, iconTint) =
                                downloadedFileVisual(file)

                            SectionRow(
                                title = file.name,
                                subtitle = downloadedFileMetadata(
                                    file,
                                    uiState.settings.language,
                                ),
                                icon = icon,
                                iconTint = iconTint,
                                scrollableTitle = true,
                                onClick = {
                                    onOpenFile(file)
                                },
                                trailing = {
                                    RowActionButton(
                                        contentDescription = notesLabel("删除", "Delete"),
                                        icon = Icons.Outlined.Delete,
                                        onClick = {
                                            onDeleteFile(file)
                                        },
                                        tint = MaterialTheme.colorScheme.error,
                                        containerColor =
                                            LocalNotesExtraColors.current.danger.copy(
                                                alpha = 0.12f
                                            ),
                                    )
                                },
                            )

                            if (index < uiState.disk.downloadedFiles.lastIndex) {
                                SectionDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadTransfersBottomSheet(
    uiState: NotesUiState,
    onDismiss: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    val strings = stringsFor(uiState.settings.language)
    val busy = uiState.disk.transferActionBusy

    val hasTransferring =
        uiState.disk.downloadTransfers.any {
            it.phase.isTransferring
        }

    val hasResumable = uiState.disk.downloadTransfers.any { it.phase.isResumable }

    val globalActionLabel =
        when (uiState.settings.language) {
            AppLanguage.ZH_CN ->
                if (hasTransferring) "全部暂停" else "全部继续"

            AppLanguage.EN_US ->
                if (hasTransferring) "Pause all" else "Resume all"
        }

    NotesModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = strings.transfers.activeTransfers,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleLarge,
            )
            TransferActions(
                label = globalActionLabel, pause = hasTransferring,
                showToggle = hasTransferring || hasResumable,
                showDelete = hasTransferring || hasResumable,
                busy = busy, language = uiState.settings.language,
                onPauseAll = onPauseAll, onResumeAll = onResumeAll, onDeleteAll = onDeleteAll,
            )

            SectionListCard {
                uiState.disk.downloadTransfers.forEachIndexed { index, transfer ->
                    TransferProgressRow(
                        fileName = transfer.fileName,
                        progress = if (transfer.totalBytes > 0L) {
                            transfer.fraction
                        } else {
                            null
                        },
                    ) {
                        when (transfer.phase) {
                            DownloadPhase.TRANSFERRING -> {
                                RowActionButton(
                                    contentDescription = notesLabel("暂停", "Pause"),
                                    icon = Icons.Outlined.Pause,
                                    enabled = !busy,
                                    onClick = {
                                        onPauseDownload(transfer.transferId)
                                    },
                                )
                            }

                            // A paused and a failed download offer the same two actions: an explicit
                            // retry, or a destructive cancel.
                            DownloadPhase.PAUSED, DownloadPhase.FAILED -> {
                                RowActionButton(
                                    contentDescription = notesLabel("继续", "Resume"),
                                    icon = Icons.Outlined.PlayArrow,
                                    enabled = !busy,
                                    onClick = {
                                        onResumeDownload(transfer.transferId)
                                    },
                                )

                                RowActionButton(
                                    contentDescription = notesLabel("删除", "Delete"),
                                    icon = Icons.Outlined.Delete,
                                    enabled = !busy,
                                    onClick = {
                                        onDeleteDownload(transfer.transferId)
                                    },
                                    tint = MaterialTheme.colorScheme.error,
                                    containerColor =
                                        LocalNotesExtraColors.current.danger.copy(
                                            alpha = 0.12f
                                        ),
                                )
                            }

                            // A cancel in flight is transitional: its row has no action left to offer.
                            DownloadPhase.CANCELING -> Unit
                        }
                    }

                    if (index < uiState.disk.downloadTransfers.lastIndex) {
                        SectionDivider()
                    }
                }
            }
        }
    }
}

private enum class UploadSubPage {
    CREATE_FOLDER,
    UPLOAD_FILES,
}

@Composable
private fun UploadBottomSheet(
    folderName: String,
    onFolderNameChange: (String) -> Unit,
    uploadCandidates: List<UploadCandidate>,
    uploadTransfers: List<UploadTransferEntry>,
    isUploading: Boolean,
    transferActionBusy: Boolean,
    onDismiss: () -> Unit,
    onCreateFolder: () -> Unit,
    onPickFiles: () -> Unit,
    onRemoveCandidate: (UploadCandidate) -> Unit,
    onClearCandidates: () -> Unit,
    onUpload: () -> Unit,
    onPauseUpload: (String) -> Unit,
    onResumeUpload: (String) -> Unit,
    onDeleteUploadTransfer: (String) -> Unit,
    onPauseAllUploads: () -> Unit,
    onResumeAllUploads: () -> Unit,
    onDeleteAllUploads: () -> Unit,
    language: AppLanguage,
    strings: com.notes.notes.core.AppStrings,
) {
    var currentPage by rememberSaveable {
        mutableStateOf(UploadSubPage.CREATE_FOLDER)
    }

    val transfersInFlight = uploadTransfers.isNotEmpty()

    val creating = currentPage == UploadSubPage.CREATE_FOLDER
    val canModifyUploadCandidates = !transferActionBusy && !isUploading
    val hasUploadCandidates = uploadCandidates.isNotEmpty()
    val actions: (@Composable () -> Unit)? = if (!creating && transfersInFlight) null else {
        {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (creating) {
                    SheetAction(
                        label = strings.common.create, style = SheetActionStyle.Primary,
                        enabled = folderName.isNotBlank(), onClick = onCreateFolder,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val uploadWeight = if (LocalDensity.current.fontScale > 1.15f) 1.45f else 2f
                    SheetAction(
                        label = strings.fileDisk.pickFiles,
                        enabled = canModifyUploadCandidates, onClick = onPickFiles,
                        modifier = Modifier.weight(1f),
                    )
                    SheetAction(
                        label = strings.fileDisk.clearSelectedFiles, style = SheetActionStyle.Quiet,
                        enabled = canModifyUploadCandidates && hasUploadCandidates, onClick = onClearCandidates,
                        modifier = Modifier.weight(1f),
                    )
                    SheetAction(
                        label = strings.common.upload, style = SheetActionStyle.Primary,
                        enabled = canModifyUploadCandidates && hasUploadCandidates, onClick = onUpload,
                        modifier = Modifier.weight(uploadWeight),
                    )
                }
            }
        }
    }

    NotesModalBottomSheet(
        onDismissRequest = onDismiss,
        scrollKey = currentPage to transfersInFlight,
        footer = actions,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = if (actions == null) 18.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val room = maxWidth / LocalDensity.current.fontScale
                val title = if (creating) strings.fileDisk.createFolderTitle else strings.fileDisk.uploadFilesTitle
                val switches = @Composable {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InfoPill(
                            label = strings.fileDisk.uploadTypeDirectory,
                            highlighted = creating,
                            onClick = { currentPage = UploadSubPage.CREATE_FOLDER },
                        )
                        InfoPill(
                            label = strings.fileDisk.uploadTypeFile,
                            highlighted = !creating,
                            onClick = { currentPage = UploadSubPage.UPLOAD_FILES },
                        )
                    }
                }
                if (room >= 238.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            modifier = Modifier.weight(1f),
                            style = if (room >= 292.dp) MaterialTheme.typography.titleLarge
                            else MaterialTheme.typography.titleMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        switches()
                    }
                } else {
                    // Keep the switch reachable at accessibility font sizes.
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                        Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
                        switches()
                    }
                }
            }

            if (creating) {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = onFolderNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.fileDisk.dirName) },
                    singleLine = true,
                )
            } else {
                /*
                 * Once the batch exists, the selection UI disappears entirely. This makes it
                 * impossible for the screen to suggest that another file can be appended to a
                 * paused/in-progress batch.
                 */
                if (transfersInFlight) {
                    UploadTransferPanel(
                        transfers = uploadTransfers,
                        busy = transferActionBusy,
                        language = language,
                        onPause = onPauseUpload,
                        onResume = onResumeUpload,
                        onDelete = onDeleteUploadTransfer,
                        onPauseAll = onPauseAllUploads,
                        onResumeAll = onResumeAllUploads,
                        onDeleteAll = onDeleteAllUploads,
                    )
                } else {
                    if (uploadCandidates.isEmpty()) {
                        GlassPanel {
                            Text(
                                text = strings.fileDisk.emptySelectionHint,
                                modifier = Modifier.padding(
                                    horizontal = 16.dp,
                                    vertical = 16.dp,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color =
                                    LocalNotesExtraColors.current.textMuted,
                            )
                        }
                    } else {
                        SectionListCard {
                            uploadCandidates.forEachIndexed { index, candidate ->
                                val (icon, iconTint) =
                                    transferFileVisual(candidate.displayName)

                                SectionRow(
                                    title = candidate.displayName,
                                    subtitle = if (candidate.sizeBytes > 0L) {
                                        formatFileSize(
                                            candidate.sizeBytes,
                                            language,
                                        )
                                    } else {
                                        null
                                    },
                                    icon = icon,
                                    iconTint = iconTint,
                                    trailing = {
                                        RowActionButton(
                                            contentDescription = notesLabel("删除", "Delete"),
                                            icon = Icons.Outlined.Delete,
                                            enabled =
                                                !transferActionBusy &&
                                                        !isUploading,
                                            onClick = {
                                                onRemoveCandidate(candidate)
                                            },
                                            tint =
                                                MaterialTheme.colorScheme.error,
                                            containerColor =
                                                MaterialTheme.colorScheme.error.copy(
                                                    alpha = 0.12f
                                                ),
                                        )
                                    },
                                )

                                if (index < uploadCandidates.lastIndex) {
                                    SectionDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UploadTransferPanel(
    transfers: List<UploadTransferEntry>,
    busy: Boolean,
    language: AppLanguage,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onDelete: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    val hasTransferring =
        transfers.any {
            it.phase == UploadPhase.TRANSFERRING
        }

    val hasPaused =
        transfers.any {
            it.phase == UploadPhase.PAUSED
        }

    val hasDeletable =
        transfers.any {
            it.phase != UploadPhase.METADATA_PENDING
        }

    val globalActionLabel =
        when (language) {
            AppLanguage.ZH_CN ->
                if (hasTransferring) "全部暂停" else "全部继续"

            AppLanguage.EN_US ->
                if (hasTransferring) "Pause all" else "Resume all"
        }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TransferActions(
            label = globalActionLabel, pause = hasTransferring,
            showToggle = hasTransferring || hasPaused, showDelete = hasDeletable,
            busy = busy, language = language,
            onPauseAll = onPauseAll, onResumeAll = onResumeAll, onDeleteAll = onDeleteAll,
        )

        SectionListCard {
            transfers.forEachIndexed { index, transfer ->
                val progress = when {
                    transfer.phase == UploadPhase.METADATA_PENDING -> {
                        1f
                    }

                    transfer.fileBytes > 0L -> {
                        (
                                transfer.transferredBytes.toFloat() /
                                        transfer.fileBytes.toFloat()
                                ).coerceIn(0f, 1f)
                    }

                    else -> {
                        null
                    }
                }

                TransferProgressRow(
                    fileName = transfer.displayName,
                    progress = progress,
                ) {
                    when (transfer.phase) {
                        UploadPhase.TRANSFERRING -> {
                            RowActionButton(
                                contentDescription = notesLabel("暂停", "Pause"),
                                icon = Icons.Outlined.Pause,
                                enabled = !busy,
                                onClick = {
                                    onPause(transfer.transferId)
                                },
                            )
                        }

                        UploadPhase.PAUSED -> {
                            RowActionButton(
                                contentDescription = notesLabel("继续", "Resume"),
                                icon = Icons.Outlined.PlayArrow,
                                enabled = !busy,
                                onClick = {
                                    onResume(transfer.transferId)
                                },
                            )

                            RowActionButton(
                                contentDescription = notesLabel("删除", "Delete"),
                                icon = Icons.Outlined.Delete,
                                enabled = !busy,
                                onClick = {
                                    onDelete(transfer.transferId)
                                },
                                tint = MaterialTheme.colorScheme.error,
                                containerColor =
                                    LocalNotesExtraColors.current.danger.copy(
                                        alpha = 0.12f
                                    ),
                            )
                        }

                        UploadPhase.METADATA_PENDING -> {
                            // OSS upload already completed. Metadata retry is automatic.
                        }
                    }
                }

                if (index < transfers.lastIndex) {
                    SectionDivider()
                }
            }
        }
    }
}

@Composable
private fun TransferProgressRow(
    fileName: String,
    progress: Float?,
    actions: @Composable () -> Unit,
) {
    val (icon, iconTint) =
        transferFileVisual(fileName)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 12.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(
            icon = icon,
            background = null,
            tint = iconTint,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (progress != null) {
                Text(
                    text = "${(progress.coerceIn(0f, 1f) * 100f).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = LocalNotesExtraColors.current.textMuted,
                )
            }
            if (progress == null) {
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = {
                        progress.coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions()
        }
    }
}

/** Explicit, destructive confirmation before a transfer's resumable state is thrown away. */
@Composable
private fun ConfirmCancelTransferDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    strings: com.notes.notes.core.AppStrings,
) {
    NotesAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { Button(onClick = onConfirm) { Text(strings.transfers.cancelTransfer) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.common.close) } },
        title = { Text(strings.transfers.cancelTransferTitle) },
        text = { Text(strings.transfers.cancelTransferBody) },
    )
}

@Composable
private fun ConfirmDeleteAllTransfersDialog(
    language: AppLanguage,
    isUpload: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val title =
        when (language) {
            AppLanguage.ZH_CN ->
                if (isUpload) {
                    "删除全部上传任务？"
                } else {
                    "删除全部下载任务？"
                }

            AppLanguage.EN_US ->
                if (isUpload) {
                    "Delete all uploads?"
                } else {
                    "Delete all downloads?"
                }
        }

    val body =
        when (language) {
            AppLanguage.ZH_CN ->
                if (isUpload) {
                    "所有仍可取消的上传都会停止，并清理本地断点和 OSS 未完成分片。已经完成 OSS 上传、仅等待文件登记的项目会保留，以避免产生孤立文件。"
                } else {
                    "所有未完成下载都会停止，下载进度和对应的本地临时文件将被删除。"
                }

            AppLanguage.EN_US ->
                if (isUpload) {
                    "All cancellable uploads will stop and their local checkpoints and unfinished OSS multipart data will be cleaned. Uploads already completed in OSS and waiting only for metadata registration will be preserved."
                } else {
                    "All unfinished downloads will stop and their progress and local temporary files will be deleted."
                }
        }

    NotesAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = onConfirm,
            ) {
                Text(
                    when (language) {
                        AppLanguage.ZH_CN ->
                            "全部删除"

                        AppLanguage.EN_US ->
                            "Delete all"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
            ) {
                Text(
                    when (language) {
                        AppLanguage.ZH_CN ->
                            "取消"

                        AppLanguage.EN_US ->
                            "Cancel"
                    }
                )
            }
        },
        title = {
            Text(title)
        },
        text = {
            Text(body)
        },
    )
}

private sealed interface CancelTransferTarget {

    data class Upload(
        val transferId: String,
    ) : CancelTransferTarget

    data object UploadAll :
        CancelTransferTarget

    data object DownloadAll :
        CancelTransferTarget
}

/** The percent shown while a completed OSS object is still being registered on the backend. */
private const val FINALIZING_PERCENT = 99

@Composable
private fun RenameDialog(
    title: String,
    label: String,
    hint: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    strings: com.notes.notes.core.AppStrings,
) {
    NotesAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { Button(onClick = onConfirm) { Text(strings.common.confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.common.cancel) } },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(label) },
                    singleLine = true,
                )
                Text(hint, style = MaterialTheme.typography.bodySmall)
            }
        },
    )
}

@Composable
private fun DeleteDialog(
    title: String,
    description: String,
    targetName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    strings: com.notes.notes.core.AppStrings,
) {
    NotesAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { Button(onClick = onConfirm) { Text(strings.common.confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.common.cancel) } },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(description)
                Text(strings.fileDisk.deleteDialogWarning, style = MaterialTheme.typography.bodySmall)
                Text(targetName, style = MaterialTheme.typography.titleMedium)
            }
        },
    )
}

private fun resolveUploadCandidate(context: android.content.Context, uri: Uri): UploadCandidate? {
    val cursor = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null,
    ) ?: return null
    cursor.use {
        if (!it.moveToFirst()) return null
        val displayName = it.run {
            val index = getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) getString(index) else null
        } ?: uri.lastPathSegment ?: return null
        val sizeBytes = it.run {
            val index = getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0) getLong(index) else 0L
        }
        return UploadCandidate(uri.toString(), displayName, sizeBytes)
    }
}

private data class LazyViewportSnapshot(
    val isAtTop: Boolean,
    val totalItemsCount: Int,
    val lastVisibleIndex: Int?,
    val lastVisibleOffset: Int?,
    val lastVisibleSize: Int?,
)

@Composable
private fun rememberLazyViewportExtensionPadding(
    listState: LazyListState,
    viewportHeight: Dp,
    contentKey: Any,
): Dp {
    val density =
        LocalDensity.current

    val viewportHeightPx =
        remember(
            density,
            viewportHeight,
        ) {
            with(density) {
                viewportHeight.roundToPx()
            }
        }

    var extensionPx by
    remember(
        contentKey,
        viewportHeightPx,
    ) {
        mutableStateOf(0)
    }

    /*
     * LazyListState.layoutInfo and scroll position are observable and can
     * change on every scroll/layout pass.
     *
     * Reading them directly during composition would cause DiskScreen to
     * recompose continuously while scrolling. Observe them as a side effect
     * instead.
     */
    LaunchedEffect(
        listState,
        contentKey,
        viewportHeightPx,
    ) {
        snapshotFlow {
            val layoutInfo =
                listState.layoutInfo

            val lastVisibleItem =
                layoutInfo
                    .visibleItemsInfo
                    .lastOrNull()

            LazyViewportSnapshot(
                isAtTop =
                    listState.firstVisibleItemIndex == 0 &&
                            listState.firstVisibleItemScrollOffset == 0,
                totalItemsCount =
                    layoutInfo.totalItemsCount,
                lastVisibleIndex =
                    lastVisibleItem?.index,
                lastVisibleOffset =
                    lastVisibleItem?.offset,
                lastVisibleSize =
                    lastVisibleItem?.size,
            )
        }
            .distinctUntilChanged()
            .collect { snapshot ->
                if (
                    !snapshot.isAtTop ||
                    snapshot.totalItemsCount == 0
                ) {
                    return@collect
                }

                val lastIndex =
                    snapshot.lastVisibleIndex
                        ?: return@collect

                val lastOffset =
                    snapshot.lastVisibleOffset
                        ?: return@collect

                val lastSize =
                    snapshot.lastVisibleSize
                        ?: return@collect

                if (
                    lastIndex ==
                    snapshot.totalItemsCount - 1
                ) {
                    extensionPx =
                        (
                                viewportHeightPx -
                                        (
                                                lastOffset +
                                                        lastSize
                                                )
                                )
                            .coerceAtLeast(0)
                }
            }
    }

    return remember(
        density,
        extensionPx,
    ) {
        with(density) {
            extensionPx.toDp()
        }
    }
}

private data class DiskViewportPaddingKey(
    val isLoggedIn: Boolean,
    val isLoading: Boolean,
    val errorMessage: String,
    val statusMessage: String,
    val pathCount: Int,
    val directoryCount: Int,
    val fileCount: Int,
)

private fun formatFileSize(sizeBytes: Long, language: AppLanguage): String = when {
    sizeBytes >= 1024L * 1024L * 1024L -> String.format(language.asLocale(), "%.2f GB", sizeBytes / (1024f * 1024f * 1024f))
    sizeBytes >= 1024L * 1024L -> String.format(language.asLocale(), "%.2f MB", sizeBytes / (1024f * 1024f))
    sizeBytes >= 1024L -> String.format(language.asLocale(), "%.1f KB", sizeBytes / 1024f)
    else -> "$sizeBytes B"
}

private fun downloadedFileMetadata(file: DownloadedFileEntry, language: AppLanguage): String {
    val pieces = buildList {
        if (file.mimeType.isNotBlank()) add(file.mimeType)
        if (file.sizeBytes > 0) add(formatFileSize(file.sizeBytes, language))
    }
    return pieces.joinToString("\n")
}

private fun fileMetadata(file: FileEntry): String {
    val pieces = buildList {
        if (file.type.isNotBlank()) add(file.type.uppercase())
        if (file.creationTime.isNotBlank()) add(file.creationTime)
        if (file.lastModifiedTime.isNotBlank()) add(file.lastModifiedTime)
    }
    return pieces.joinToString("\n")
}

@Composable
private fun fileVisual(file: FileEntry): Pair<ImageVector, Color> = when (file.type.lowercase()) {
    "pdf" -> Icons.Outlined.PictureAsPdf to MaterialTheme.colorScheme.error
    "md" -> Icons.AutoMirrored.Outlined.Article to MaterialTheme.colorScheme.primary
    else -> Icons.Outlined.Description to MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun transferFileVisual(
    fileName: String,
): Pair<ImageVector, Color> {
    val extension = fileName
        .substringAfterLast('.', missingDelimiterValue = "")
        .lowercase()

    return when (extension) {
        "pdf" ->
            Icons.Outlined.PictureAsPdf to MaterialTheme.colorScheme.error

        "md",
        "markdown" ->
            Icons.AutoMirrored.Outlined.Article to MaterialTheme.colorScheme.primary

        else ->
            Icons.Outlined.Description to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
private fun downloadedFileVisual(
    file: DownloadedFileEntry,
): Pair<ImageVector, Color> =
    transferFileVisual(file.name)

private fun openDownloadedFile(
    context: android.content.Context,
    file: DownloadedFileEntry,
    fallbackMessage: String,
) {
    val uri = Uri.parse(file.contentUri)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, file.mimeType.ifBlank { "*/*" })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, file.name)
    runCatching {
        context.startActivity(chooser)
    }.onFailure {
        if (it is ActivityNotFoundException) {
            Toast.makeText(context, fallbackMessage, Toast.LENGTH_SHORT).show()
        } else {
            throw it
        }
    }
}

private fun diskThemeModeIcon(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
    ThemeMode.LIGHT -> Icons.Outlined.LightMode
    ThemeMode.DARK -> Icons.Outlined.DarkMode
}
